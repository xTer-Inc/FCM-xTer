package com.xter.fcmxter.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.core.content.ContextCompat
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.FcmReconnectLiveStatus
import com.xter.fcmxter.system.FcmWakeResult
import com.xter.fcmxter.system.ReconnectPipelineStage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.MilletLivePreviewDialog
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.OtaUpdateState

@Composable
fun DeviceScreen(
    strings: AppStrings,
    snapshot: DeviceProtectionSnapshot,
    mtalkWakeResult: FcmWakeResult?,
    reconnectStatus: FcmReconnectLiveStatus,
    otaUpdateState: OtaUpdateState,
    onProtectNow: () -> Unit,
    onOpenFullPermissions: () -> Unit,
    onOpenMiuiAutostart: () -> Unit,
    onOpenOemBackgroundPower: () -> Unit,
    onToggleAutoProtection: (Boolean) -> Unit,
    onTogglePersistentNotification: (Boolean) -> Unit,
    onWakeFcmNow: () -> Unit,
    onOpenFcmDiagnostics: () -> Unit,
    onOpenGmsBatterySettings: () -> Unit,
    onCopyWhitelist: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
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
            // Hero Status Card
            item {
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

                        OutlinedButton(
                            onClick = onOpenFullPermissions,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("device_grant_full_permissions_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.grantFullPermissionsButton,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.accentCyan
                            )
                        }
                    }
                }
            }

            // Status Grid 2x3
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusGridTile(
                            title = strings.gridWhitelist,
                            value = if (snapshot.milletContainsApp) strings.yesLabel else strings.noLabel,
                            isPositive = snapshot.milletContainsApp,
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
                            value = if (snapshot.requiredGmsItemsReady) {
                                strings.gmsLocationProtectedStatus
                            } else {
                                "${snapshot.coreGmsMatchedCount}/${snapshot.coreGmsTotalCount}"
                            },
                            isPositive = snapshot.requiredGmsItemsReady,
                            onClick = { showMilletPreview = true },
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

            // Current whitelist value card with Copy button
            item {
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
                                    contentDescription = "Copy Whitelist",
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

            // Protection Toggles Card
            item {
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

            // Diagnostic Tools Card
            item {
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

                        OutlinedButton(
                            onClick = onOpenFcmDiagnostics,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = palette.accentCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.openFcmDiagnosticsButton,
                                color = palette.accentCyan
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenMiuiAutostart,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("device_oem_autostart_button")
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = palette.accentCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.openOemAutostartButton(snapshot.romProfile.romType),
                                color = palette.accentCyan
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenOemBackgroundPower,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("device_oem_background_button")
                        ) {
                            Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, tint = palette.accentCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.openOemBackgroundButton(snapshot.romProfile.romType),
                                color = palette.accentCyan
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenGmsBatterySettings,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .testTag("device_gms_battery_button")
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = palette.accentCyan)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.openGmsBatterySettingsButton,
                                color = palette.accentCyan
                            )
                        }

                        Button(
                            onClick = onWakeFcmNow,
                            enabled = !reconnectStatus.isRunning,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 54.dp)
                                .testTag("wake_fcm_now_button")
                        ) {
                            Text(
                                text = if (reconnectStatus.isRunning) {
                                    reconnectStatus.currentStatusLine.ifBlank { strings.wakeFcmNowButton }
                                } else {
                                    strings.wakeFcmNowButton
                                }
                            )
                        }
                    }
                }
            }

            // GitHub OTA Update Card
            item {
                OtaUpdateCard(
                    strings = strings,
                    otaUpdateState = otaUpdateState,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
                    onInstallDownloadedApk = onInstallDownloadedApk
                )
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "FCM xTer v${BuildConfig.VERSION_NAME}",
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

@Composable
private fun OtaUpdateCard(
    strings: AppStrings,
    otaUpdateState: OtaUpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = otaUpdateState is OtaUpdateState.UpdateAvailable ||
            otaUpdateState is OtaUpdateState.Downloading ||
            otaUpdateState is OtaUpdateState.ReadyToInstall,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ota_update_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SystemUpdate,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = strings.updateSectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.updateCurrentVersionLabel(BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = palette.subtleText
                        )
                    }
                }
            }

            when (otaUpdateState) {
                OtaUpdateState.Idle -> Unit
                OtaUpdateState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = strings.updateCheckingLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.subtleText
                        )
                    }
                }
                is OtaUpdateState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = palette.statusGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = strings.updateUpToDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.statusGreen
                        )
                    }
                }
                is OtaUpdateState.UpdateAvailable -> {
                    val release = otaUpdateState.release
                    Text(
                        text = strings.updateAvailableTitle(release.tagName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.statusGreen
                    )
                    if (release.changelog.isNotBlank()) {
                        Text(
                            text = release.changelog,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.subtleText,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlowingPillButton(
                        text = strings.updateDownloadInstallButton,
                        onClick = onDownloadAndInstallUpdate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_update_button")
                    )
                }
                is OtaUpdateState.Downloading -> {
                    val pct = (otaUpdateState.progress * 100f).toInt().coerceIn(0, 100)
                    Text(
                        text = strings.updateDownloadingLabel(pct),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accentCyan,
                        fontWeight = FontWeight.SemiBold
                    )
                    LinearProgressIndicator(
                        progress = { otaUpdateState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
                is OtaUpdateState.ReadyToInstall -> {
                    Text(
                        text = strings.updatePermissionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
                    )
                    GlowingPillButton(
                        text = strings.updateReadyToInstallButton,
                        onClick = onInstallDownloadedApk,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("install_update_button")
                    )
                }
                is OtaUpdateState.Error -> {
                    Text(
                        text = otaUpdateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.statusAmber
                    )
                }
            }

            if (otaUpdateState !is OtaUpdateState.Downloading) {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = otaUpdateState !is OtaUpdateState.Checking,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .testTag("check_updates_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.updateCheckButton,
                        color = palette.accentCyan
                    )
                }
            }
        }
    }
}
