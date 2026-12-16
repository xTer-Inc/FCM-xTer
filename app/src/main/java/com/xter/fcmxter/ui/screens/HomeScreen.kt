package com.xter.fcmxter.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.VpnKey
import com.xter.fcmxter.system.ChineseRomType
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.FcmReconnectLiveStatus
import com.xter.fcmxter.system.FcmWakeResult
import com.xter.fcmxter.system.GmsDiagnosticStatus
import com.xter.fcmxter.system.InstalledAppInfo
import com.xter.fcmxter.system.ReconnectPipelineStage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.HomeUiState
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.MilletLivePreviewDialog
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun HomeScreen(
    strings: AppStrings,
    homeState: HomeUiState,
    snapshot: DeviceProtectionSnapshot,
    mtalkWakeResult: FcmWakeResult?,
    reconnectStatus: FcmReconnectLiveStatus,
    selectedPackages: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onToggleShowSystemApps: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onWakeFcmNow: () -> Unit,
    onLaunchFcmDiagnostics: () -> Unit,
    onOpenGmsBatterySettings: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onOpenOemBackgroundPower: () -> Unit,
    onProtectNow: () -> Unit,
    onCopyWhitelist: () -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onRequestIgnoreBattery: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    var showMilletPreview by remember { mutableStateOf(false) }

    val milletPackages = remember(snapshot.rawMilletNoRestrict) {
        com.xter.fcmxter.system.SystemProtectionHelper.parseMilletPackages(snapshot.rawMilletNoRestrict).toSet()
    }

    val filteredApps = remember(
        homeState.apps,
        homeState.searchQuery,
        homeState.showSystemApps
    ) {
        val query = homeState.searchQuery.trim()
        homeState.apps.filter { app ->
            val typeOk = homeState.showSystemApps || !app.isSystemApp
            val queryOk = query.isEmpty() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            typeOk && queryOk
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            when {
                homeState.isLoadingApps -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp + navBottom),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1. Google Play Services FCM Diagnostics & Continuous GPS Card
                        item(key = "fcm_diagnostics_card") {
                            FcmDiagnosticsCard(
                                strings = strings,
                                snapshot = snapshot,
                                gmsStatus = homeState.gmsStatus,
                                mtalkWakeResult = mtalkWakeResult,
                                reconnectStatus = reconnectStatus,
                                onWakeFcmNow = onWakeFcmNow,
                                onLaunchFcmDiagnostics = onLaunchFcmDiagnostics,
                                onOpenGmsBatterySettings = onOpenGmsBatterySettings,
                                onOpenOemAutostart = onOpenOemAutostart,
                                onOpenOemBackgroundPower = onOpenOemBackgroundPower,
                                onInspectMillet = { showMilletPreview = true }
                            )
                        }

                        // 2. Clean First-Launch Setup Card if Write Settings or Battery needed
                        if (snapshot.needsFirstLaunchSetup) {
                            item(key = "clean_setup_card") {
                                CleanFirstLaunchCard(
                                    strings = strings,
                                    snapshot = snapshot,
                                    onRequestWriteSettings = onRequestWriteSettings,
                                    onRequestIgnoreBattery = onRequestIgnoreBattery
                                )
                            }
                        }

                        // 3. Search + Filter Card
                        item(key = "search_filter_card") {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 20.dp
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    OutlinedTextField(
                                        value = homeState.searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        placeholder = {
                                            Text(
                                                text = strings.searchAppsHint,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Search, contentDescription = strings.searchAppsHint)
                                        },
                                        trailingIcon = {
                                            if (homeState.searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { onSearchQueryChange("") }) {
                                                    Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("app_search_input")
                                    )

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilterChip(
                                            selected = homeState.showSystemApps,
                                            onClick = onToggleShowSystemApps,
                                            label = {
                                                Text(
                                                    text = if (homeState.showSystemApps) strings.filterAllApps else strings.filterUserApps,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = palette.accentCyan.copy(alpha = 0.25f),
                                                selectedLabelColor = palette.accentCyan
                                            ),
                                            modifier = Modifier.testTag("filter_system_apps_chip")
                                        )

                                        Text(
                                            text = strings.selectedAppsCount(selectedPackages.size),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.accentCyan
                                        )
                                    }
                                }
                            }
                        }

                        // 4. App List Items or Empty State
                        if (filteredApps.isEmpty()) {
                            item(key = "empty_apps_card") {
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Search,
                                            contentDescription = null,
                                            tint = palette.subtleText,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = strings.noAppsFound,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = palette.subtleText
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredApps, key = { it.packageName }) { app ->
                                AppItemRow(
                                    app = app,
                                    checked = selectedPackages.contains(app.packageName) ||
                                        milletPackages.contains(app.packageName),
                                    onToggle = { onTogglePackage(app.packageName) },
                                    onOpenDetails = { onOpenAppDetails(app.packageName) }
                                )
                            }
                        }

                        // 5. Copyright Footer inside LazyColumn
                        item(key = "home_copyright_footer") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp, bottom = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = strings.copyrightFooter,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                    modifier = Modifier.testTag("copyright_footer")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showMilletPreview) {
            MilletLivePreviewDialog(
                strings = strings,
                rawMilletString = snapshot.rawMilletNoRestrict,
                onCopyWhitelist = onCopyWhitelist,
                onProtectNow = onProtectNow,
                onDismiss = { showMilletPreview = false }
            )
        }
    }
}

@Composable
private fun FcmDiagnosticsCard(
    strings: AppStrings,
    snapshot: DeviceProtectionSnapshot,
    gmsStatus: GmsDiagnosticStatus,
    mtalkWakeResult: FcmWakeResult?,
    reconnectStatus: FcmReconnectLiveStatus,
    onWakeFcmNow: () -> Unit,
    onLaunchFcmDiagnostics: () -> Unit,
    onOpenGmsBatterySettings: () -> Unit,
    onOpenOemAutostart: () -> Unit,
    onOpenOemBackgroundPower: () -> Unit,
    onInspectMillet: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val romProfile = snapshot.romProfile
    val coreMatched = gmsStatus.coreGmsMatchedCount
    val coreTotal = gmsStatus.coreGmsTotalCount.coerceAtLeast(5)
    val locationGreen = gmsStatus.gmsWhitelistedInMillet && coreMatched == coreTotal

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 24.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row with Host Status & Live ROM Engine Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.accentCyan.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = palette.accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.fcmDiagnosticsCardTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.fcmDiagnosticsSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.subtleText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Universal Chinese ROM Engine Badge
            StatusBadgePill(
                icon = Icons.Filled.Shield,
                label = "${strings.romEngineBadgePrefix}: ${romProfile.oemDisplayName} (${romProfile.romVersionLabel})",
                color = palette.accentCyan,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_rom_engine_badge")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Status Grid Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val mtalkLabel = when {
                    mtalkWakeResult?.mtalkReachable == true ->
                        "FCM 5228: OK\nReachable (${mtalkWakeResult.latencyMs}ms)"
                    mtalkWakeResult != null && !mtalkWakeResult.mtalkReachable -> {
                        val detail = strings.mtalkUnreachableStatus
                            .substringAfter("(", "Offline")
                            .removeSuffix(")")
                        "FCM 5228: Offline\n$detail"
                    }
                    else -> "FCM 5228\nmtalk.google.com"
                }
                val mtalkColor = when {
                    mtalkWakeResult == null -> palette.statusGreen
                    mtalkWakeResult.mtalkReachable -> palette.statusGreen
                    else -> palette.statusAmber
                }
                StatusBadgePill(
                    icon = Icons.Filled.CheckCircle,
                    label = mtalkLabel,
                    color = mtalkColor,
                    modifier = Modifier.weight(1f)
                )
                StatusBadgePill(
                    icon = if (locationGreen) Icons.Filled.CheckCircle else Icons.Filled.MyLocation,
                    label = if (locationGreen) {
                        strings.gmsLocationProtectedBadge
                    } else {
                        strings.gmsLocationMissingBadge(coreMatched, coreTotal)
                    },
                    color = if (locationGreen) palette.statusGreen else palette.statusAmber,
                    onClick = onInspectMillet,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_gms_location_badge")
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadgePill(
                    icon = Icons.Filled.VpnKey,
                    label = if (reconnectStatus.vpnPrepared) {
                        strings.reconnectVpnReadyBadge
                    } else {
                        strings.reconnectVpnGrantHintBadge
                    },
                    color = if (reconnectStatus.vpnPrepared) palette.statusGreen else palette.statusAmber,
                    modifier = Modifier.weight(1f)
                )
                StatusBadgePill(
                    icon = if (snapshot.writeSettingsGranted) Icons.Filled.Shield else Icons.Filled.Tune,
                    label = if (snapshot.writeSettingsGranted) {
                        strings.reconnectShizukuActiveBadge
                    } else {
                        strings.gmsWhitelistedLabel(gmsStatus.totalWhitelistedCount)
                    },
                    color = if (snapshot.writeSettingsGranted) palette.statusGreen else palette.accentCyan,
                    modifier = Modifier.weight(1f)
                )
            }

            // Chinese ROM Architectural Clarification Note
            val romArchNote = when (romProfile.romType) {
                ChineseRomType.HYPEROS_MIUI -> strings.hyperOsLocationArchNote
                ChineseRomType.ORIGINOS_FUNTOUCH -> strings.originOsArchNote
                ChineseRomType.COLOROS_REALME -> strings.colorOsArchNote
                ChineseRomType.GENERIC_ANDROID -> null
            }
            if (romArchNote != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = romArchNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subtleText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentCyan.copy(alpha = 0.08f))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("home_rom_arch_note")
                )
            }

            // Live 3-stage reconnect pipeline feedback box
            AnimatedVisibility(
                visible = reconnectStatus.stage != ReconnectPipelineStage.IDLE &&
                    (reconnectStatus.isRunning || reconnectStatus.completedTrail.isNotBlank())
            ) {
                val feedbackColor = when {
                    reconnectStatus.isRunning -> palette.accentCyan
                    mtalkWakeResult?.mtalkReachable == true -> palette.statusGreen
                    else -> palette.statusAmber
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(feedbackColor.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("home_reconnect_live_feedback")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (reconnectStatus.isRunning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = feedbackColor
                            )
                        } else {
                            Icon(
                                imageVector = if (mtalkWakeResult?.mtalkReachable == true) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.Warning
                                },
                                contentDescription = null,
                                tint = feedbackColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (reconnectStatus.isRunning) {
                                reconnectStatus.currentStatusLine
                            } else {
                                reconnectStatus.completedTrail.ifBlank { reconnectStatus.currentStatusLine }
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                            color = feedbackColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (reconnectStatus.isRunning && reconnectStatus.completedTrail.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = reconnectStatus.completedTrail,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = palette.subtleText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Button: 3-Stage Airplane-Mode-Free FCM Wake & Reconnect Engine
            GlowingPillButton(
                text = if (reconnectStatus.isRunning) {
                    reconnectStatus.currentStatusLine.ifBlank { strings.wakeFcmNowButton }
                } else {
                    strings.wakeFcmNowButton
                },
                enabled = !reconnectStatus.isRunning,
                onClick = onWakeFcmNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_wake_fcm_button")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Secondary Button: Launch Native GMS FCM Diagnostics Screen
            OutlinedButton(
                onClick = onLaunchFcmDiagnostics,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("launch_fcm_diagnostics_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = palette.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.launchFcmDiagnosticsButton,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentCyan
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Tertiary Row: 1-Tap OEM Autostart & Background Power Shortcuts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenOemAutostart,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("home_oem_autostart_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = strings.openOemAutostartButton(romProfile.romType),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = palette.accentCyan,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenOemBackgroundPower,
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("home_oem_background_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.BatteryChargingFull,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = strings.openOemBackgroundButton(romProfile.romType),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                        color = palette.accentCyan,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quaternary Button: Open GMS App Info for Battery "No restrictions" and Location "All the time"
            OutlinedButton(
                onClick = onOpenGmsBatterySettings,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("open_gms_battery_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = palette.accentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.openGmsBatterySettingsButton,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentCyan
                )
            }
        }
    }
}

@Composable
private fun StatusBadgePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .then(
                if (onClick != null) {
                    Modifier.minimumInteractiveComponentSize()
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f))
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.SansSerif,
                fontSize = 11.5.sp,
                lineHeight = 14.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CleanFirstLaunchCard(
    strings: AppStrings,
    snapshot: DeviceProtectionSnapshot,
    onRequestWriteSettings: () -> Unit,
    onRequestIgnoreBattery: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = palette.statusAmber,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = strings.setupCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.setupCardSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Step 1: Battery
            if (!snapshot.batteryOptimizationIgnored) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.setupBatteryStepLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRequestIgnoreBattery,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("grant_battery_button")
                    ) {
                        Text(strings.setupBatteryButton, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Step 2: Write Settings
            if (!snapshot.writeSettingsGranted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.setupWriteSettingsStepLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onRequestWriteSettings,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("grant_write_settings_button")
                    ) {
                        Text(strings.setupWriteSettingsButton, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppItemRow(
    app: InstalledAppInfo,
    checked: Boolean,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox for instant toggle into MILLET_NO_RESTRICT_APP
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("app_checkbox_${app.packageName}")
            )

            Spacer(modifier = Modifier.width(4.dp))

            // App Icon
            if (app.iconBitmap != null) {
                Image(
                    bitmap = app.iconBitmap,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.glassFillElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.label.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accentCyan
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Label & Package (tap row to open App Info & Battery Settings)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDetails)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isSystemApp) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SYS",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = palette.subtleText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.subtleText.copy(alpha = 0.15f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = palette.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // 1-Tap App Details / Battery Button
            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier.testTag("app_details_button_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = "Open App Details & Battery Settings",
                    tint = palette.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
