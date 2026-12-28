package com.xter.fcmxter.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.AccessControlResult
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.CloudUserProfile
import com.xter.fcmxter.cloud.DeviceHardwareSpecs
import com.xter.fcmxter.system.RomProfile
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.OtaUpdateState
import java.util.Locale

private enum class ProfileSubPage {
    DEVCHECK, ACCOUNT, UPDATE, DONATE, LEGAL
}

private enum class LegalDialogType {
    PRIVACY, TERMS, OPENSOURCE
}

@Composable
fun ProfileScreen(
    strings: AppStrings,
    userProfile: CloudUserProfile?,
    hardwareSpecs: DeviceHardwareSpecs,
    romProfile: RomProfile,
    accessResult: AccessControlResult,
    otaUpdateState: OtaUpdateState,
    isCloudOffline: Boolean,
    unreadNotificationsCount: Int,
    onOpenInbox: () -> Unit,
    onOpenAdminChat: () -> Unit = {},
    onOpenWeatherHub: () -> Unit = {},
    onSignOut: () -> Unit,
    onSaveQrToGallery: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var activeSubPage by remember { mutableStateOf<ProfileSubPage?>(null) }
    var showSignOutConfirm by remember { mutableStateOf(false) }
    var activeLegalDialog by remember { mutableStateOf<LegalDialogType?>(null) }

    val shortDeviceId = remember(hardwareSpecs.deviceId) {
        val raw = hardwareSpecs.deviceId
        if (raw.length <= 16) raw else "${raw.take(8)}...${raw.takeLast(6)}"
    }
    val hasUpdateAvailable = otaUpdateState is OtaUpdateState.UpdateAvailable ||
        otaUpdateState is OtaUpdateState.ReadyToInstall
    val isApproved = accessResult.gateStatus == AccessGateStatus.APPROVED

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isCloudOffline) {
                item(key = "profile_offline_banner") {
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

            // 1. Google User Header Card + Sign Out
            item(key = "profile_user_header") {
                LiquidGlassCard(
                    elevated = true,
                    cornerRadius = 24.dp,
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
                                if (hardwareSpecs.deviceRegionModel.isNotBlank()) {
                                    Text(
                                        text = hardwareSpecs.deviceRegionModel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accentCyan,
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

            // 2. Hub Menu Cards -> Dedicated Sub-Pages
            item(key = "profile_hub_devcheck") {
                ProfileHubRowCard(
                    icon = Icons.Filled.DeveloperBoard,
                    iconTint = palette.accentCyan,
                    title = strings.profileHardwareTitle,
                    subtitle = strings.profileHubDevCheckSubtitle,
                    badgeText = hardwareSpecs.deviceRegionModel.ifBlank { null },
                    badgeColor = palette.accentCyan,
                    onClick = { activeSubPage = ProfileSubPage.DEVCHECK },
                    modifier = Modifier.testTag("profile_hub_devcheck")
                )
            }

            item(key = "profile_hub_account") {
                ProfileHubRowCard(
                    icon = Icons.Filled.VerifiedUser,
                    iconTint = if (isApproved) palette.statusGreen else palette.statusAmber,
                    title = strings.profileHubAccountTitle,
                    subtitle = userProfile?.email?.ifBlank { strings.gateDeviceIdLabel } ?: strings.gateDeviceIdLabel,
                    badgeText = buildString {
                        append(if (isApproved) strings.profileHubAccountApproved else strings.profileHubAccountPending)
                        if (unreadNotificationsCount > 0) {
                            append(" • $unreadNotificationsCount")
                        }
                    },
                    badgeColor = if (isApproved) palette.statusGreen else palette.statusAmber,
                    onClick = { activeSubPage = ProfileSubPage.ACCOUNT },
                    modifier = Modifier.testTag("profile_hub_account")
                )
            }

            item(key = "profile_hub_weather_hub") {
                ProfileHubRowCard(
                    icon = Icons.Filled.WbSunny,
                    iconTint = palette.statusAmber,
                    title = "Thời tiết & Lịch Việt",
                    subtitle = "4 tab: Widget • Giao diện • Thời tiết • Lịch",
                    badgeText = "MỚI",
                    badgeColor = palette.accentCyan,
                    onClick = onOpenWeatherHub,
                    modifier = Modifier.testTag("profile_hub_weather_hub")
                )
            }

            item(key = "profile_hub_admin_chat") {
                ProfileHubRowCard(
                    icon = Icons.Filled.Forum,
                    iconTint = palette.accentCyan,
                    title = strings.profileHubAdminChatTitle,
                    subtitle = strings.profileHubAdminChatSubtitle,
                    badgeText = if (unreadNotificationsCount > 0) unreadNotificationsCount.toString() else null,
                    badgeColor = palette.statusAmber,
                    onClick = onOpenAdminChat,
                    modifier = Modifier.testTag("profile_hub_admin_chat")
                )
            }

            item(key = "profile_hub_update") {
                ProfileHubRowCard(
                    icon = Icons.Filled.SystemUpdate,
                    iconTint = if (hasUpdateAvailable) palette.statusGreen else palette.accentCyan,
                    title = strings.updateSectionTitle,
                    subtitle = strings.profileHubUpdateSubtitle,
                    badgeText = if (hasUpdateAvailable) "NEW" else "v${BuildConfig.VERSION_NAME}",
                    badgeColor = if (hasUpdateAvailable) palette.statusGreen else palette.accentCyan,
                    onClick = { activeSubPage = ProfileSubPage.UPDATE },
                    modifier = Modifier.testTag("profile_hub_update")
                )
            }

            item(key = "profile_hub_donate") {
                ProfileHubRowCard(
                    icon = Icons.Filled.Favorite,
                    iconTint = palette.accentMagenta,
                    title = strings.profileSupportTitle,
                    subtitle = strings.profileHubSupportSubtitle,
                    onClick = { activeSubPage = ProfileSubPage.DONATE },
                    modifier = Modifier.testTag("profile_hub_donate")
                )
            }

            item(key = "profile_hub_legal") {
                ProfileHubRowCard(
                    icon = Icons.Filled.Gavel,
                    iconTint = palette.accentCyan,
                    title = strings.profileLegalTitle,
                    subtitle = strings.profileHubLegalSubtitle,
                    onClick = { activeSubPage = ProfileSubPage.LEGAL },
                    modifier = Modifier.testTag("profile_hub_legal")
                )
            }

            // 3. Footer
            item(key = "profile_footer") {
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

    // Dedicated Full-Screen Sub-Pages with top-left iOS 27 Liquid Glass Circular Back Button
    activeSubPage?.let { subPage ->
        val subPageTitle = when (subPage) {
            ProfileSubPage.DEVCHECK -> strings.profileHardwareTitle
            ProfileSubPage.ACCOUNT -> strings.profileHubAccountTitle
            ProfileSubPage.UPDATE -> strings.updateSectionTitle
            ProfileSubPage.DONATE -> strings.profileSupportTitle
            ProfileSubPage.LEGAL -> strings.profileLegalTitle
        }

        Dialog(
            onDismissRequest = { activeSubPage = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler { activeSubPage = null }

            LiquidMeshBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .imePadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxSize()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCircleBackButton(
                                onClick = { activeSubPage = null },
                                contentDescription = strings.backLabel,
                                modifier = Modifier.testTag("profile_subpage_back_button")
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = subPageTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 28.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (subPage) {
                                ProfileSubPage.DEVCHECK -> {
                                    item(key = "sub_devcheck") {
                                        DevCheckDetailsCard(
                                            strings = strings,
                                            hardwareSpecs = hardwareSpecs,
                                            romProfile = romProfile
                                        )
                                    }
                                }

                                ProfileSubPage.ACCOUNT -> {
                                    item(key = "sub_account") {
                                        LiquidGlassCard(
                                            elevated = true,
                                            cornerRadius = 22.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("profile_account_detail_card")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(18.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                val statusColor = if (isApproved) palette.statusGreen else palette.statusAmber
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Filled.VerifiedUser,
                                                        contentDescription = null,
                                                        tint = statusColor,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = if (isApproved) {
                                                            strings.profileHubAccountApproved
                                                        } else {
                                                            strings.profileHubAccountPending
                                                        },
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = statusColor
                                                    )
                                                }

                                                HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

                                                SpecRow(
                                                    label = "Email",
                                                    value = userProfile?.email.orEmpty().ifBlank { "-" }
                                                )
                                                SpecRow(
                                                    label = strings.devCheckBrandModel,
                                                    value = hardwareSpecs.deviceRegionModel.ifBlank {
                                                        "${hardwareSpecs.brand} ${hardwareSpecs.model}".trim()
                                                    }
                                                )
                                                SpecRow(
                                                    label = strings.gateDeviceIdLabel,
                                                    value = hardwareSpecs.deviceId
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    LiquidGlassButton(
                                                        text = strings.copyButtonLabel,
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(hardwareSpecs.deviceId))
                                                            onShowMessage(strings.profileCopyDeviceIdToast)
                                                        },
                                                        leadingIcon = Icons.Filled.ContentCopy,
                                                        tintColor = palette.accentCyan,
                                                        cornerRadius = 16.dp,
                                                        minHeight = 48.dp,
                                                        modifier = Modifier.weight(1f)
                                                    )

                                                    LiquidGlassButton(
                                                        text = strings.inboxSectionTitle,
                                                        onClick = {
                                                            activeSubPage = null
                                                            onOpenInbox()
                                                        },
                                                        leadingIcon = Icons.Filled.Forum,
                                                        tintColor = palette.accentCyan,
                                                        cornerRadius = 16.dp,
                                                        minHeight = 48.dp,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("profile_open_inbox_button")
                                                    )
                                                }

                                                LiquidGlassButton(
                                                    text = strings.gateSignOutButton,
                                                    onClick = { showSignOutConfirm = true },
                                                    leadingIcon = Icons.AutoMirrored.Filled.Logout,
                                                    tintColor = palette.statusRed,
                                                    textColor = palette.statusRed,
                                                    borderColor = palette.statusRed.copy(alpha = 0.45f),
                                                    cornerRadius = 16.dp,
                                                    minHeight = 48.dp,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }

                                ProfileSubPage.UPDATE -> {
                                    item(key = "sub_update") {
                                        ProfileOtaUpdateCard(
                                            strings = strings,
                                            otaUpdateState = otaUpdateState,
                                            onCheckForUpdates = onCheckForUpdates,
                                            onDownloadAndInstallUpdate = onDownloadAndInstallUpdate,
                                            onInstallDownloadedApk = onInstallDownloadedApk
                                        )
                                    }
                                }

                                ProfileSubPage.DONATE -> {
                                    item(key = "sub_donate") {
                                        DonateSupportCard(
                                            strings = strings,
                                            onSaveQrToGallery = onSaveQrToGallery,
                                            onShowMessage = onShowMessage,
                                            modifier = Modifier.testTag("profile_donate_card")
                                        )
                                    }
                                }

                                ProfileSubPage.LEGAL -> {
                                    item(key = "sub_author") {
                                        LiquidGlassCard(
                                            cornerRadius = 22.dp,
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
                                            }
                                        }
                                    }

                                    item(key = "sub_legal_buttons") {
                                        LiquidGlassCard(
                                            cornerRadius = 22.dp,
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
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        LiquidGlassModalDialog(onDismissRequest = { showSignOutConfirm = false }) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.profileSignOutConfirmTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.otaTitleColor
                    )
                    Text(
                        text = strings.profileSignOutConfirmDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.otaBodyColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showSignOutConfirm = false }) {
                            Text(text = strings.updateCancelButton, color = palette.otaSubtitleColor)
                        }
                        TextButton(
                            onClick = {
                                showSignOutConfirm = false
                                activeSubPage = null
                                onSignOut()
                            }
                        ) {
                            Text(
                                text = strings.gateSignOutButton,
                                color = palette.statusRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    activeLegalDialog?.let { legalType ->
        val (dialogTitle, dialogBody) = when (legalType) {
            LegalDialogType.PRIVACY -> strings.profilePrivacyTitle to strings.profilePrivacyBody
            LegalDialogType.TERMS -> strings.profileTermsTitle to strings.profileTermsBody
            LegalDialogType.OPENSOURCE -> strings.profileOssTitle to strings.profileOssBody
        }
        LiquidGlassModalDialog(onDismissRequest = { activeLegalDialog = null }) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = dialogTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.otaTitleColor,
                        fontWeight = FontWeight.Bold
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = dialogBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.otaBodyColor
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { activeLegalDialog = null }) {
                            Text(text = strings.closeLabel, color = palette.accentCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHubRowCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = iconTint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = false,
        cornerRadius = 20.dp,
        onClick = onClick,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(badgeColor.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.subtleText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun DevCheckDetailsCard(
    strings: AppStrings,
    hardwareSpecs: DeviceHardwareSpecs,
    romProfile: RomProfile
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 22.dp,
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
            SpecGroupSection(
                icon = Icons.Filled.PhoneAndroid,
                title = strings.profileGroupSystem,
                rows = listOf(
                    strings.devCheckManufacturer to hardwareSpecs.manufacturer,
                    strings.devCheckBrandModel to hardwareSpecs.deviceRegionModel.ifBlank {
                        "${hardwareSpecs.brand} ${hardwareSpecs.model}".trim()
                    },
                    strings.devCheckRomVersion to romProfile.romVersionLabel,
                    strings.devCheckAndroidSdk to "Android ${hardwareSpecs.androidVersion} (API ${hardwareSpecs.sdkInt})",
                    strings.devCheckSecurityPatch to hardwareSpecs.securityPatch.ifBlank { "-" },
                    strings.devCheckBuildId to hardwareSpecs.buildId.ifBlank { "-" },
                    strings.devCheckKernel to hardwareSpecs.kernelVersion.ifBlank { "-" },
                    strings.devCheckLocation to hardwareSpecs.locationText.ifBlank { strings.devCheckLocationUnavailable }
                )
            )

            HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

            SpecGroupSection(
                icon = Icons.Filled.Memory,
                title = strings.profileGroupCpuMem,
                rows = listOf(
                    strings.devCheckSoc to hardwareSpecs.soc.ifBlank { "-" },
                    strings.devCheckCpuCores to strings.devCheckCoresValue(hardwareSpecs.cpuCores),
                    strings.devCheckAbis to hardwareSpecs.supportedAbis.ifBlank { "-" },
                    strings.devCheckRam to "${hardwareSpecs.ramUsedMb} MB / ${hardwareSpecs.ramTotalMb} MB",
                    strings.devCheckStorage to String.format(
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
                    strings.devCheckResolution to "${hardwareSpecs.screenResolution} px",
                    strings.devCheckDensity to "${hardwareSpecs.screenDensityDpi} dpi",
                    strings.devCheckRefreshRate to String.format(Locale.US, "%.0f Hz", hardwareSpecs.refreshRateHz),
                    strings.devCheckSupportedHz to hardwareSpecs.supportedRefreshRates.ifBlank { "-" }
                )
            )

            HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))

            SpecGroupSection(
                icon = Icons.Filled.BatteryChargingFull,
                title = strings.profileGroupBattery,
                rows = listOf(
                    strings.devCheckBatteryLevel to "${hardwareSpecs.batteryPercent}% (${
                        if (hardwareSpecs.batteryCharging) strings.devCheckBatteryCharging else strings.devCheckBatteryDischarging
                    })",
                    strings.devCheckTemperature to String.format(Locale.US, "%.1f °C", hardwareSpecs.batteryTempC),
                    strings.devCheckVoltage to "${hardwareSpecs.batteryVoltageMv} mV",
                    strings.devCheckTechnology to hardwareSpecs.batteryTech
                )
            )
        }
    }
}

@Composable
private fun ProfileOtaUpdateCard(
    strings: AppStrings,
    otaUpdateState: OtaUpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onInstallDownloadedApk: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 22.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("profile_ota_update_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_fcm_zero_logo),
                    contentDescription = strings.appTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(48.dp)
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
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${strings.updateCurrentVersionLabel(BuildConfig.VERSION_NAME)} • Build ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = palette.subtleText
                    )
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
                            maxLines = 6,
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
                LiquidGlassButton(
                    text = strings.updateCheckButton,
                    onClick = onCheckForUpdates,
                    enabled = otaUpdateState !is OtaUpdateState.Checking,
                    leadingIcon = Icons.Filled.Refresh,
                    tintColor = palette.accentCyan,
                    cornerRadius = 16.dp,
                    minHeight = 50.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_check_updates_button")
                )
            }
        }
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
            SpecRow(label = label, value = value)
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String
) {
    val palette = LocalLiquidPalette.current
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
