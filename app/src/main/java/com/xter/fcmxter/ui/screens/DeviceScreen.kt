package com.xter.fcmxter.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.system.ChineseRomType
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.FcmReconnectLiveStatus
import com.xter.fcmxter.system.FcmWakeResult
import com.xter.fcmxter.system.GmsDiagnosticStatus
import com.xter.fcmxter.system.ReconnectPipelineStage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.HomeUiState
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.MilletLivePreviewDialog
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun DeviceScreen(
    strings: AppStrings,
    homeState: HomeUiState,
    snapshot: DeviceProtectionSnapshot,
    mtalkWakeResult: FcmWakeResult?,
    reconnectStatus: FcmReconnectLiveStatus,
    onProtectNow: () -> Unit,
    onOpenFullPermissions: () -> Unit,
    onOpenMiuiAutostart: () -> Unit,
    onOpenOemBackgroundPower: () -> Unit,
    onToggleAutoProtection: (Boolean) -> Unit,
    onTogglePersistentNotification: (Boolean) -> Unit,
    onWakeFcmNow: () -> Unit,
    onLaunchFcmDiagnostics: () -> Unit,
    onOpenGmsBatterySettings: () -> Unit,
    onCopyWhitelist: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    onRequestIgnoreBattery: () -> Unit,
    onOpenSetEdit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val context = LocalContext.current
    var showMilletPreview by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onTogglePersistentNotification(true)
    }
    val heroColor = when {
        snapshot.isOverallProtected -> palette.statusGreen
        snapshot.writeSettingsGranted -> palette.statusAmber
        else -> palette.statusRed
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp + navBottom),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Clean First-Launch Setup Card (moved from HomeScreen)
            if (snapshot.needsFirstLaunchSetup) {
                item(key = "device_first_launch_setup") {
                    CleanFirstLaunchCard(
                        strings = strings,
                        snapshot = snapshot,
                        onRequestIgnoreBattery = onRequestIgnoreBattery,
                        onRequestWriteSettings = onRequestWriteSettings,
                        onOpenFullPermissions = onOpenFullPermissions
                    )
                }
            }

            // 2. Hero Status Card
            item(key = "device_hero") {
                LiquidGlassCard(
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_hero_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        heroColor.copy(alpha = 0.20f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .background(heroColor.copy(alpha = 0.22f))
                                    .border(1.5.dp, heroColor, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (snapshot.isOverallProtected) {
                                        Icons.Filled.Shield
                                    } else {
                                        Icons.Filled.Warning
                                    },
                                    contentDescription = null,
                                    tint = heroColor,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.romEngineBadgePrefix}: ${snapshot.romProfile.oemDisplayName} • ${snapshot.romProfile.romVersionLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = palette.accentCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .testTag("device_rom_engine_badge")
                                )
                                Text(
                                    text = if (snapshot.isOverallProtected) {
                                        strings.heroProtected
                                    } else {
                                        strings.heroNeedsAttention
                                    },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = heroColor
                                )
                                Text(
                                    text = if (snapshot.isOverallProtected) {
                                        strings.heroProtectedDesc
                                    } else {
                                        strings.heroNeedsAttentionDesc
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        GlowingPillButton(
                            text = strings.protectNowButton,
                            onClick = onProtectNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("protect_now_button")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        LiquidGlassButton(
                            text = strings.grantFullPermissionsButton,
                            onClick = onOpenFullPermissions,
                            leadingIcon = Icons.Filled.Shield,
                            tintColor = palette.accentCyan,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_grant_full_permissions_button")
                        )
                    }
                }
            }

            // 2.5. SetEdit Entry Card (relocated from main navigation bar)
            item(key = "device_setedit_entry_card") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSetEdit)
                        .testTag("device_open_setedit_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.accentCyan.copy(alpha = 0.16f))
                                .border(
                                    1.dp,
                                    palette.accentCyan.copy(alpha = 0.38f),
                                    RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = strings.tabSetEdit,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.tabSetEdit,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Chỉnh sửa System / Secure / Global & danh sách Auto-Start",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.subtleText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Mở SetEdit",
                            tint = palette.subtleText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // 3. FCM & Location Diagnostics Card (moved from HomeScreen, zero duplicate Heartbeat button)
            item(key = "device_fcm_diagnostics_card") {
                FcmDiagnosticsCard(
                    strings = strings,
                    snapshot = snapshot,
                    gmsStatus = homeState.gmsStatus,
                    mtalkWakeResult = mtalkWakeResult,
                    reconnectStatus = reconnectStatus,
                    onLaunchFcmDiagnostics = onLaunchFcmDiagnostics,
                    onShowMilletPreview = { showMilletPreview = true }
                )
            }

            // 4. Status Grid 2x3
            item(key = "device_status_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusGridTile(
                            title = if (snapshot.romProfile.usesMilletTable) {
                                strings.gridWhitelist
                            } else {
                                snapshot.romProfile.oemDisplayName
                            },
                            value = if (snapshot.romProfile.usesMilletTable) {
                                if (snapshot.milletContainsApp) strings.yesLabel else strings.noLabel
                            } else {
                                when (snapshot.romProfile.romType) {
                                    ChineseRomType.ORIGINOS_FUNTOUCH -> "PEM/Keep-Alive"
                                    ChineseRomType.COLOROS_REALME -> "Athena/Keep-Alive"
                                    else -> "Keep-Alive"
                                }
                            },
                            isPositive = if (snapshot.romProfile.usesMilletTable) {
                                snapshot.milletContainsApp
                            } else {
                                snapshot.isBackgroundReady || snapshot.persistentNotificationActive
                            },
                            modifier = Modifier.weight(1f)
                        )
                        StatusGridTile(
                            title = strings.gridAutostart,
                            value = if (snapshot.fcmZeroAutostartGranted) {
                                strings.yesLabel
                            } else if (snapshot.autostartCheckSupported) {
                                strings.noLabel
                            } else {
                                strings.openOemAutostartButton(snapshot.romProfile.romType)
                            },
                            isPositive = snapshot.fcmZeroAutostartGranted,
                            onClick = onOpenMiuiAutostart,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusGridTile(
                            title = strings.gridSelfMaintenance,
                            value = if (snapshot.writeSettingsGranted) {
                                strings.grantedLabel
                            } else {
                                strings.noLabel
                            },
                            isPositive = snapshot.writeSettingsGranted,
                            modifier = Modifier.weight(1f)
                        )
                        StatusGridTile(
                            title = strings.gridAutoProtection,
                            value = if (snapshot.automaticProtectionEnabled) {
                                strings.enabledLabel
                            } else {
                                strings.disabledLabel
                            },
                            isPositive = snapshot.automaticProtectionEnabled,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusGridTile(
                            title = strings.gridGmsItems,
                            value = if (!snapshot.romProfile.usesMilletTable) {
                                when (snapshot.romProfile.romType) {
                                    ChineseRomType.ORIGINOS_FUNTOUCH -> "OriginOS • PEM/Keep-Alive"
                                    ChineseRomType.COLOROS_REALME -> "ColorOS • Athena/Keep-Alive"
                                    else -> "${snapshot.romProfile.oemDisplayName} • Keep-Alive"
                                }
                            } else if (snapshot.requiredGmsItemsReady) {
                                strings.gmsLocationProtectedStatus
                            } else {
                                "${snapshot.coreGmsMatchedCount}/${snapshot.coreGmsTotalCount}"
                            },
                            isPositive = snapshot.requiredGmsItemsReady,
                            onClick = {
                                if (snapshot.romProfile.usesMilletTable) {
                                    showMilletPreview = true
                                } else {
                                    onOpenOemBackgroundPower()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("device_gms_location_tile")
                        )
                        StatusGridTile(
                            title = strings.gridBackgroundMode,
                            value = if (snapshot.isBackgroundReady) strings.enabledLabel else strings.disabledLabel,
                            isPositive = snapshot.isBackgroundReady,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 5. Current whitelist value card with Copy button
            item(key = "device_whitelist_card") {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.currentWhitelistTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = onCopyWhitelist) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = strings.copyButtonLabel,
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                )
                                .padding(12.dp)
                        ) {
                            Text(
                                text = snapshot.rawMilletNoRestrict.ifBlank { strings.currentWhitelistEmpty },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = if (snapshot.rawMilletNoRestrict.isNotBlank()) {
                                    palette.accentCyan
                                } else {
                                    palette.subtleText
                                }
                            )
                        }
                    }
                }
            }

            // 6. Protection Toggles Card
            item(key = "device_protection_toggles") {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = strings.protectionTogglesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        ToggleRow(
                            title = strings.autoProtectionTitle,
                            subtitle = strings.autoProtectionDesc,
                            checked = snapshot.automaticProtectionEnabled,
                            onCheckedChange = onToggleAutoProtection,
                            testTag = "auto_protection_switch"
                        )

                        ToggleRow(
                            title = strings.persistentNotificationTitle,
                            subtitle = strings.persistentNotificationDesc,
                            checked = snapshot.persistentNotificationActive,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled &&
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onTogglePersistentNotification(wantEnabled)
                                }
                            },
                            testTag = "persistent_notification_switch"
                        )
                    }
                }
            }

            // 7. Diagnostic Tools Card (Single authoritative Heartbeat Wake button & shortcuts)
            item(key = "device_tools_card") {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.toolsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (mtalkWakeResult != null || reconnectStatus.stage != ReconnectPipelineStage.IDLE) {
                            val pillColor = when {
                                reconnectStatus.isRunning -> palette.accentCyan
                                mtalkWakeResult?.mtalkReachable == true -> palette.statusGreen
                                else -> palette.statusAmber
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pillColor.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (reconnectStatus.isRunning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = pillColor
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (mtalkWakeResult?.mtalkReachable == true) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = pillColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = when {
                                        reconnectStatus.isRunning -> reconnectStatus.currentStatusLine
                                        reconnectStatus.completedTrail.isNotBlank() -> reconnectStatus.completedTrail
                                        mtalkWakeResult?.mtalkReachable == true ->
                                            strings.mtalkReachableStatus(mtalkWakeResult.latencyMs)
                                        else -> strings.mtalkUnreachableStatus
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                    color = pillColor
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = strings.openOemAutostartButton(snapshot.romProfile.romType),
                                onClick = onOpenMiuiAutostart,
                                leadingIcon = Icons.Filled.Shield,
                                tintColor = palette.accentCyan,
                                cornerRadius = 16.dp,
                                minHeight = 52.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("device_oem_autostart_button")
                            )

                            LiquidGlassButton(
                                text = strings.openOemBackgroundButton(snapshot.romProfile.romType),
                                onClick = onOpenOemBackgroundPower,
                                leadingIcon = Icons.Filled.BatteryChargingFull,
                                tintColor = palette.accentCyan,
                                cornerRadius = 16.dp,
                                minHeight = 52.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("device_oem_background_button")
                            )
                        }

                        LiquidGlassButton(
                            text = strings.openGmsBatterySettingsButton,
                            onClick = onOpenGmsBatterySettings,
                            leadingIcon = Icons.Filled.LocationOn,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 52.dp,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("device_gms_battery_button")
                        )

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
                                .testTag("wake_fcm_now_button")
                        )
                    }
                }
            }

            // 8. Version & Copyright Footer
            item(key = "device_footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "xTer Flow v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.subtleText.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("device_version_footer")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.copyrightFooter,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("copyright_footer")
                    )
                    Spacer(modifier = Modifier.height(40.dp))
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
private fun CleanFirstLaunchCard(
    strings: AppStrings,
    snapshot: DeviceProtectionSnapshot,
    onRequestIgnoreBattery: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    onOpenFullPermissions: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("first_launch_setup_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(palette.statusAmber.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = palette.statusAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.setupCardTitle,
                        style = MaterialTheme.typography.titleSmall,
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
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassButton(
                        text = strings.setupBatteryButton,
                        onClick = onRequestIgnoreBattery,
                        tintColor = palette.accentCyan,
                        cornerRadius = 12.dp,
                        minHeight = 48.dp,
                        fontSize = 12.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("setup_battery_button")
                    )
                }
            }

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
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassButton(
                        text = strings.setupWriteSettingsButton,
                        onClick = onRequestWriteSettings,
                        tintColor = palette.accentCyan,
                        cornerRadius = 12.dp,
                        minHeight = 48.dp,
                        fontSize = 12.sp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("setup_write_settings_button")
                    )
                }
            }

            LiquidGlassButton(
                text = strings.setupOpenXiaomiEditorButton,
                onClick = onOpenFullPermissions,
                tintColor = palette.accentCyan,
                cornerRadius = 14.dp,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_unified_permissions_button")
            )

            Text(
                text = strings.setupRestrictedNote,
                style = MaterialTheme.typography.labelSmall,
                color = palette.subtleText
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FcmDiagnosticsCard(
    strings: AppStrings,
    snapshot: DeviceProtectionSnapshot,
    gmsStatus: GmsDiagnosticStatus,
    mtalkWakeResult: FcmWakeResult?,
    reconnectStatus: FcmReconnectLiveStatus,
    onLaunchFcmDiagnostics: () -> Unit,
    onShowMilletPreview: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val mtalkOk = mtalkWakeResult?.mtalkReachable == true
    val usesMillet = snapshot.romProfile.usesMilletTable
    val gmsOk = gmsStatus.gmsWhitelistedInMillet &&
        gmsStatus.gmsPersistentWhitelisted &&
        gmsStatus.locationFusedWhitelisted

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 24.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fcm_diagnostics_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(palette.accentCyan.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = strings.fcmDiagnosticsCardTitle,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.fcmDiagnosticsCardTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (mtalkOk && mtalkWakeResult != null) {
                            strings.mtalkReachableStatus(mtalkWakeResult.latencyMs)
                        } else {
                            strings.fcmDiagnosticsSubtitle
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (mtalkOk) palette.statusGreen else palette.subtleText
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiagnosticBadge(
                    label = "${snapshot.romProfile.oemDisplayName} • ${snapshot.romProfile.romVersionLabel}",
                    isPositive = true,
                    modifier = Modifier.testTag("device_diag_rom_engine_badge")
                )
                DiagnosticBadge(
                    label = if (mtalkOk && mtalkWakeResult != null) {
                        "FCM 5228 (${mtalkWakeResult.latencyMs}ms)"
                    } else {
                        "FCM 5228"
                    },
                    isPositive = mtalkOk
                )
                DiagnosticBadge(
                    label = when {
                        !usesMillet -> when (snapshot.romProfile.romType) {
                            ChineseRomType.ORIGINOS_FUNTOUCH -> "OriginOS • PEM/Keep-Alive"
                            ChineseRomType.COLOROS_REALME -> "ColorOS • Athena/Keep-Alive"
                            else -> "Keep-Alive Engine"
                        }
                        gmsOk -> "${strings.gmsLocationProtectedStatus} • ${strings.milletLivePreviewTapHint}"
                        else -> strings.gmsLocationMissingBadge(
                            gmsStatus.coreGmsMatchedCount,
                            gmsStatus.coreGmsTotalCount
                        )
                    },
                    isPositive = if (usesMillet) gmsOk else true,
                    onClick = if (usesMillet) onShowMilletPreview else null,
                    modifier = Modifier.testTag("gms_location_millet_badge")
                )
                if (reconnectStatus.externalVpnActive) {
                    DiagnosticBadge(
                        label = strings.externalVpnActiveBadge,
                        isPositive = true
                    )
                }
                if (snapshot.writeSettingsGranted) {
                    DiagnosticBadge(
                        label = "WRITE_SETTINGS OK",
                        isPositive = true
                    )
                }
            }

            val romArchNote = when (snapshot.romProfile.romType) {
                ChineseRomType.HYPEROS_MIUI -> strings.hyperOsLocationArchNote
                ChineseRomType.ORIGINOS_FUNTOUCH -> strings.originOsArchNote
                ChineseRomType.COLOROS_REALME -> strings.colorOsArchNote
                ChineseRomType.GENERIC_ANDROID -> strings.colorOsArchNote
            }
            Text(
                text = romArchNote,
                style = MaterialTheme.typography.labelSmall,
                color = palette.subtleText
            )

            LiquidGlassButton(
                text = strings.launchFcmDiagnosticsButton,
                onClick = onLaunchFcmDiagnostics,
                leadingIcon = Icons.Filled.Bolt,
                tintColor = palette.accentCyan,
                cornerRadius = 16.dp,
                minHeight = 48.dp,
                fontSize = 13.sp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("launch_fcm_diagnostics_button")
            )
        }
    }
}

@Composable
private fun DiagnosticBadge(
    label: String,
    isPositive: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val tint = if (isPositive) palette.statusGreen else palette.statusAmber

    val clickModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.16f))
            .then(clickModifier)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            color = tint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatusGridTile(
    title: String,
    value: String,
    isPositive: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val accent = if (isPositive) palette.statusGreen else palette.statusAmber

    LiquidGlassCard(
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = palette.subtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalLiquidPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.subtleText
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
