package com.xter.fcmxter.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.CloudUserProfile
import com.xter.fcmxter.cloud.DeviceHardwareSpecs
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.OtaUpdateState
import java.util.Locale

private enum class LegalDialogType {
    PRIVACY, TERMS, OPENSOURCE
}

@Composable
fun ProfileScreen(
    strings: AppStrings,
    userProfile: CloudUserProfile?,
    hardwareSpecs: DeviceHardwareSpecs,
    otaUpdateState: OtaUpdateState,
    isCloudOffline: Boolean,
    onSignOut: () -> Unit,
    onSaveQrToGallery: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var showSignOutConfirm by remember { mutableStateOf(false) }
    var activeLegalDialog by remember { mutableStateOf<LegalDialogType?>(null) }

    val shortDeviceId = remember(hardwareSpecs.deviceId) {
        val raw = hardwareSpecs.deviceId
        if (raw.length <= 16) raw else "${raw.take(8)}...${raw.takeLast(6)}"
    }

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
            if (isCloudOffline) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.statusAmber.copy(alpha = 0.14f))
                            .border(1.dp, palette.statusAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = strings.forceUpdateOfflineBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.statusAmber,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("cloud_offline_banner")
                        )
                    }
                }
            }

            // 1. Google User Card + Sign Out
            item {
                LiquidGlassCard(
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_user_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentCyan.copy(alpha = 0.18f))
                                    .border(
                                        1.5.dp,
                                        Brush.linearGradient(listOf(palette.accentCyan, palette.accentMagenta)),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                val photoUrl = userProfile?.photoUrl.orEmpty()
                                if (photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = photoUrl,
                                        contentDescription = userProfile?.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val initial = userProfile?.displayName?.firstOrNull()?.uppercaseChar()?.toString()
                                    if (!initial.isNullOrBlank()) {
                                        Text(
                                            text = initial,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accentCyan
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Person,
                                            contentDescription = null,
                                            tint = palette.accentCyan,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile?.displayName?.ifBlank { "Google User" } ?: "Google User",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!userProfile?.email.isNullOrBlank()) {
                                    Text(
                                        text = userProfile.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.subtleText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(palette.accentCyan.copy(alpha = 0.14f))
                                            .border(
                                                1.dp,
                                                palette.accentCyan.copy(alpha = 0.35f),
                                                RoundedCornerShape(8.dp)
                                            )
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "${strings.gateDeviceIdLabel}: $shortDeviceId",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = palette.accentCyan,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(hardwareSpecs.deviceId))
                                            onShowMessage(strings.profileCopyDeviceIdToast)
                                        },
                                        modifier = Modifier.testTag("copy_device_id_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ContentCopy,
                                            contentDescription = strings.copyButtonLabel,
                                            tint = palette.accentCyan,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        LiquidGlassButton(
                            text = strings.gateSignOutButton,
                            onClick = { showSignOutConfirm = true },
                            leadingIcon = Icons.AutoMirrored.Filled.Logout,
                            tintColor = palette.statusRed,
                            textColor = palette.statusRed,
                            borderColor = palette.statusRed.copy(alpha = 0.45f),
                            cornerRadius = 18.dp,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_sign_out_button")
                        )
                    }
                }
            }

            // 2. DevCheck-Style Hardware & Display Specs
            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_devcheck_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.DeveloperBoard,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.profileHardwareTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        SpecGroupSection(
                            icon = Icons.Filled.PhoneAndroid,
                            title = strings.profileGroupSystem,
                            rows = listOf(
                                "Manufacturer" to hardwareSpecs.manufacturer,
                                "Brand / Model" to "${hardwareSpecs.brand} ${hardwareSpecs.model}".trim(),
                                "Android / SDK" to "Android ${hardwareSpecs.androidVersion} (API ${hardwareSpecs.sdkInt})",
                                "Security Patch" to hardwareSpecs.securityPatch.ifBlank { "-" },
                                "Build ID" to hardwareSpecs.buildId.ifBlank { "-" },
                                "Kernel" to hardwareSpecs.kernelVersion.ifBlank { "-" }
                            )
                        )

                        HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

                        SpecGroupSection(
                            icon = Icons.Filled.Memory,
                            title = strings.profileGroupCpuMem,
                            rows = listOf(
                                "SoC / Hardware" to hardwareSpecs.soc.ifBlank { "-" },
                                "CPU Cores" to "${hardwareSpecs.cpuCores} cores",
                                "Supported ABIs" to hardwareSpecs.supportedAbis.ifBlank { "-" },
                                "RAM (Used / Total)" to "${hardwareSpecs.ramUsedMb} MB / ${hardwareSpecs.ramTotalMb} MB",
                                "Storage (Free / Total)" to String.format(
                                    Locale.US,
                                    "%.2f GB / %.2f GB",
                                    hardwareSpecs.storageFreeGb,
                                    hardwareSpecs.storageTotalGb
                                )
                            )
                        )

                        HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

                        SpecGroupSection(
                            icon = Icons.Filled.DisplaySettings,
                            title = strings.profileGroupDisplay,
                            rows = listOf(
                                "Resolution" to "${hardwareSpecs.screenResolution} px",
                                "Density DPI" to "${hardwareSpecs.screenDensityDpi} dpi",
                                "Refresh Rate" to String.format(Locale.US, "%.0f Hz", hardwareSpecs.refreshRateHz),
                                "Supported Hz" to hardwareSpecs.supportedRefreshRates.ifBlank { "-" }
                            )
                        )

                        HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

                        SpecGroupSection(
                            icon = Icons.Filled.BatteryChargingFull,
                            title = strings.profileGroupBattery,
                            rows = listOf(
                                "Battery Level" to "${hardwareSpecs.batteryPercent}% (${if (hardwareSpecs.batteryCharging) "Charging" else "Discharging"})",
                                "Temperature" to String.format(Locale.US, "%.1f °C", hardwareSpecs.batteryTempC),
                                "Voltage" to "${hardwareSpecs.batteryVoltageMv} mV",
                                "Technology" to hardwareSpecs.batteryTech
                            )
                        )
                    }
                }
            }

            // 3. Support / Donate (Exact preserved DonateScreen content & wording)
            item {
                DonateSupportCard(
                    strings = strings,
                    onSaveQrToGallery = onSaveQrToGallery,
                    onShowMessage = onShowMessage,
                    modifier = Modifier.testTag("profile_donate_card")
                )
            }

            // 4. App & Software Info Card
            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_app_info_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.profileAppInfoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_fcm_zero_logo),
                                contentDescription = strings.appTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.dp,
                                        palette.accentCyan.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.appTitle} v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Build ${BuildConfig.VERSION_CODE} • ${strings.profileAuthorLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        LiquidGlassButton(
                            text = strings.updateCheckButton,
                            onClick = onCheckForUpdates,
                            enabled = otaUpdateState !is OtaUpdateState.Checking && otaUpdateState !is OtaUpdateState.Downloading,
                            leadingIcon = Icons.Filled.Refresh,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_check_updates_button")
                        )
                    }
                }
            }

            // 5. Policies & Legal
            item {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_legal_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Gavel,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.profileLegalTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        LiquidGlassButton(
                            text = strings.profilePrivacyTitle,
                            onClick = { activeLegalDialog = LegalDialogType.PRIVACY },
                            leadingIcon = Icons.Filled.PrivacyTip,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_privacy_button")
                        )

                        LiquidGlassButton(
                            text = strings.profileTermsTitle,
                            onClick = { activeLegalDialog = LegalDialogType.TERMS },
                            leadingIcon = Icons.Filled.Description,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_terms_button")
                        )

                        LiquidGlassButton(
                            text = strings.profileOssTitle,
                            onClick = { activeLegalDialog = LegalDialogType.OPENSOURCE },
                            leadingIcon = Icons.Filled.Code,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_oss_button")
                        )
                    }
                }
            }

            item {
                Text(
                    text = "${strings.copyrightFooter} • xTer-Inc",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("copyright_footer")
                )
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            containerColor = palette.otaModalSurface,
            title = {
                Text(
                    text = strings.profileSignOutConfirmTitle,
                    color = palette.otaTitleColor
                )
            },
            text = {
                Text(
                    text = strings.profileSignOutConfirmDesc,
                    color = palette.otaBodyColor
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    }
                ) {
                    Text(
                        text = strings.gateSignOutButton,
                        color = palette.statusRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(text = strings.updateCancelButton, color = palette.otaSubtitleColor)
                }
            }
        )
    }

    activeLegalDialog?.let { legalType ->
        val (dialogTitle, dialogBody) = when (legalType) {
            LegalDialogType.PRIVACY -> strings.profilePrivacyTitle to strings.profilePrivacyBody
            LegalDialogType.TERMS -> strings.profileTermsTitle to strings.profileTermsBody
            LegalDialogType.OPENSOURCE -> strings.profileOssTitle to strings.profileOssBody
        }
        AlertDialog(
            onDismissRequest = { activeLegalDialog = null },
            containerColor = palette.otaModalSurface,
            title = {
                Text(
                    text = dialogTitle,
                    color = palette.otaTitleColor,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = dialogBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.otaBodyColor
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { activeLegalDialog = null }) {
                    Text(text = strings.closeLabel, color = palette.accentCyan)
                }
            }
        )
    }
}

@Composable
private fun SpecGroupSection(
    icon: ImageVector,
    title: String,
    rows: List<Pair<String, String>>
) {
    val palette = LocalLiquidPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accentCyan,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = palette.accentCyan
            )
        }
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subtleText,
                    modifier = Modifier.weight(0.45f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = value.ifBlank { "-" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.55f)
                )
            }
        }
    }
}
