package com.xter.fcmxter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.cloud.RemoteForceUpdateConfig
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.GitHubUpdateManager
import com.xter.fcmxter.update.OtaUpdateState
import java.util.Locale

@Composable
fun ForceUpdateDialog(
    strings: AppStrings,
    config: RemoteForceUpdateConfig,
    otaUpdateState: OtaUpdateState,
    onUpdateNowClick: () -> Unit,
    onInstallDownloadedApk: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val context = LocalContext.current

    val versionTag = config.latestVersionName.ifBlank {
        if (config.latestVersionCode > 0L) "build ${config.latestVersionCode}" else "latest"
    }
    val displayMessage = config.message.ifBlank { strings.forceUpdateDefaultMessage }
    val browserUrl = config.resolveDownloadUrl(BuildConfig.FLAVOR)
        .ifBlank { GitHubUpdateManager.RELEASES_PAGE_URL }

    Dialog(
        onDismissRequest = { /* Mandatory update cannot be dismissed */ },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = palette.otaModalSurface,
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .border(
                        width = 1.4.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(palette.statusAmber, palette.accentCyan, palette.accentMagenta)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("force_update_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(palette.statusAmber.copy(alpha = 0.18f))
                                .border(1.2.dp, palette.statusAmber.copy(alpha = 0.6f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = strings.forceUpdateTitle,
                                tint = palette.statusAmber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.forceUpdateTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.otaTitleColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) → $versionTag",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = palette.accentCyan
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp, max = 200.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.otaChangelogSurface)
                            .border(1.dp, palette.otaModalBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        Text(
                            text = displayMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                            color = palette.otaBodyColor
                        )
                    }

                    when (otaUpdateState) {
                        is OtaUpdateState.Downloading -> {
                            val pct = (otaUpdateState.progress * 100f).toInt().coerceIn(0, 100)
                            val sizeLine = if (otaUpdateState.totalBytes > 0L) {
                                val dlMb = otaUpdateState.downloadedBytes / (1024f * 1024f)
                                val totMb = otaUpdateState.totalBytes / (1024f * 1024f)
                                String.format(Locale.US, "%.1f / %.1f MB", dlMb, totMb)
                            } else {
                                versionTag
                            }
                            Text(
                                text = "${strings.updateDownloadingLabel(pct)} • $sizeLine",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = palette.accentCyan
                            )
                            LinearProgressIndicator(
                                progress = { otaUpdateState.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                            )
                        }

                        is OtaUpdateState.ReadyToInstall -> {
                            Text(
                                text = strings.updatePermissionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.statusGreen
                            )
                            GlowingPillButton(
                                text = strings.updateInstallNowButton,
                                onClick = onInstallDownloadedApk,
                                accentBrush = Brush.horizontalGradient(
                                    listOf(palette.statusGreen, palette.accentCyan)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_update_install_button")
                            )
                        }

                        is OtaUpdateState.Error -> {
                            Text(
                                text = otaUpdateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.statusRed
                            )
                            GlowingPillButton(
                                text = strings.forceUpdateNowButton,
                                onClick = onUpdateNowClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_update_now_button")
                            )
                        }

                        else -> {
                            GlowingPillButton(
                                text = strings.forceUpdateNowButton,
                                enabled = otaUpdateState !is OtaUpdateState.Checking,
                                onClick = onUpdateNowClick,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("force_update_now_button")
                            )
                        }
                    }

                    LiquidGlassButton(
                        text = strings.updateBrowserDownloadButton,
                        onClick = {
                            GitHubUpdateManager.openBrowserDownload(context, browserUrl)
                        },
                        tintColor = palette.accentCyan,
                        textColor = palette.accentCyan,
                        borderColor = palette.accentCyan.copy(alpha = 0.55f),
                        cornerRadius = 24.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("force_update_browser_button")
                    )
                }
            }
        }
    }
}
