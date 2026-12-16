package com.xter.fcmxter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.OtaUpdateState
import java.util.Locale

@Composable
fun OtaUpdateModalDialog(
    strings: AppStrings,
    otaUpdateState: OtaUpdateState,
    onDownload: () -> Unit,
    onInstallNow: () -> Unit,
    onRetryCheck: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val isDownloading = otaUpdateState is OtaUpdateState.Downloading

    Dialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                elevated = true,
                cornerRadius = 28.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surface.copy(
                            alpha = if (palette.isDark) 0.90f else 0.95f
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("ota_update_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (otaUpdateState) {
                        is OtaUpdateState.UpdateAvailable -> {
                            val release = otaUpdateState.release
                            ModalHeader(
                                iconTint = palette.accentCyan,
                                title = strings.updateAvailableTitle(release.tagName),
                                subtitle = "v${BuildConfig.VERSION_NAME} → ${release.tagName}"
                            )

                            if (release.changelog.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp, max = 180.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = palette.glassBorderMid.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = release.changelog,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("ota_modal_cancel_button")
                                ) {
                                    Text(
                                        text = strings.updateCancelButton,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                GlowingPillButton(
                                    text = strings.updateDownloadButton,
                                    onClick = onDownload,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ota_modal_download_button")
                                )
                            }
                        }

                        is OtaUpdateState.Downloading -> {
                            val pct = (otaUpdateState.progress * 100f).toInt().coerceIn(0, 100)
                            val sizeLine = if (otaUpdateState.totalBytes > 0L) {
                                val dlMb = otaUpdateState.downloadedBytes / (1024f * 1024f)
                                val totMb = otaUpdateState.totalBytes / (1024f * 1024f)
                                String.format(Locale.US, "%.1f / %.1f MB", dlMb, totMb)
                            } else {
                                otaUpdateState.release.tagName
                            }

                            ModalHeader(
                                iconTint = palette.accentCyan,
                                title = strings.updateSectionTitle,
                                subtitle = sizeLine
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = strings.updateDownloadingLabel(pct),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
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
                        }

                        is OtaUpdateState.ReadyToInstall -> {
                            ModalHeader(
                                iconTint = palette.statusGreen,
                                title = strings.updateAvailableTitle(otaUpdateState.release.tagName),
                                subtitle = "100% • ${otaUpdateState.release.apkName.ifBlank { "APK Ready" }}",
                                isCompleted = true
                            )

                            Text(
                                text = strings.updatePermissionNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.subtleText
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(24.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("ota_modal_close_button")
                                ) {
                                    Text(
                                        text = strings.closeLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                GlowingPillButton(
                                    text = strings.updateInstallNowButton,
                                    onClick = onInstallNow,
                                    accentBrush = Brush.horizontalGradient(
                                        listOf(palette.statusGreen, palette.accentCyan)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("ota_modal_install_button")
                                )
                            }
                        }

                        is OtaUpdateState.Error -> {
                            ModalHeader(
                                iconTint = palette.statusAmber,
                                title = strings.updateSectionTitle,
                                subtitle = "v${BuildConfig.VERSION_NAME}",
                                isError = true
                            )
                            Text(
                                text = otaUpdateState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.statusAmber
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                ) {
                                    Text(strings.closeLabel)
                                }
                                GlowingPillButton(
                                    text = strings.updateRetryButton,
                                    onClick = onRetryCheck,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ModalHeader(
    iconTint: Color,
    title: String,
    subtitle: String,
    isCompleted: Boolean = false,
    isError: Boolean = false
) {
    val palette = LocalLiquidPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.18f))
                .border(1.dp, iconTint.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    isCompleted -> Icons.Filled.CheckCircle
                    isError -> Icons.Filled.Warning
                    else -> Icons.Filled.SystemUpdate
                },
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = palette.subtleText
            )
        }
    }
}
