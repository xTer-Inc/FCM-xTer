package com.xter.fcmxter.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.system.InstalledAppInfo
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

data class UsbDebugShieldUiState(
    val enabled: Boolean = false,
    val forceDarkEnabled: Boolean = false,
    val forceDarkActive: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val usageStatsGranted: Boolean = false,
    val writeSecureGranted: Boolean = false,
    val shizukuGranted: Boolean = false,
    val isCurrentlyShielded: Boolean = false
)

@Composable
fun UsbDebugShieldCard(
    isVietnamese: Boolean,
    uiState: UsbDebugShieldUiState,
    installedApps: List<InstalledAppInfo>,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleForceDark: (Boolean) -> Unit = {},
    onTogglePackage: (String) -> Unit,
    onOpenUsageAccess: () -> Unit,
    onRestoreNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    var showPickerDialog by remember { mutableStateOf(false) }

    val title = if (isVietnamese) {
        "Tự động ẩn USB Debug khi mở app nhạy cảm"
    } else {
        "Auto-hide USB Debug for sensitive apps"
    }
    val subtitle = if (isVietnamese) {
        "Tạm tắt adb_enabled & Tùy chọn nhà phát triển khi vào app ngân hàng/eID, tự khôi phục ngay khi thoát."
    } else {
        "Temporarily disables adb_enabled & Developer Options in banking/eID apps and auto-restores when leaving."
    }
    val canWriteSecure = uiState.writeSecureGranted || uiState.shizukuGranted

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("usb_debug_shield_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = title,
                    tint = palette.accentCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = uiState.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("usb_debug_shield_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PermissionStatusPill(
                    label = if (isVietnamese) "Quyền sử dụng" else "Usage Access",
                    granted = uiState.usageStatsGranted,
                    onClick = onOpenUsageAccess,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("usb_debug_usage_access_pill")
                )
                PermissionStatusPill(
                    label = if (canWriteSecure && uiState.shizukuGranted && !uiState.writeSecureGranted) {
                        "Shizuku OK"
                    } else {
                        "WRITE_SECURE"
                    },
                    granted = canWriteSecure,
                    onClick = null,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("usb_debug_secure_perm_pill")
                )
            }

            if (uiState.isCurrentlyShielded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.statusAmber.copy(alpha = 0.14f))
                        .border(1.dp, palette.statusAmber.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isVietnamese) "Đang tạm ẩn USB Debug" else "USB Debug temporarily hidden",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.statusAmber,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRestoreNow,
                        modifier = Modifier.testTag("usb_debug_restore_now_button")
                    ) {
                        Text(
                            text = if (isVietnamese) "Khôi phục ngay" else "Restore now",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentCyan
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isVietnamese) "Force Dark theo từng ứng dụng" else "Per-app Force Dark Mode",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (uiState.forceDarkActive) {
                            if (isVietnamese) "Đang bật Force Dark cho app hiện tại" else "Active for foreground app"
                        } else {
                            if (isVietnamese) "Tự khôi phục khi rời app đã chọn (cần Shizuku)" else "Auto-restores on exit (requires Shizuku)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.forceDarkActive) palette.statusGreen else palette.subtleText
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = uiState.forceDarkEnabled,
                    onCheckedChange = onToggleForceDark,
                    modifier = Modifier.testTag("force_dark_per_app_switch")
                )
            }

            LiquidGlassButton(
                text = if (isVietnamese) {
                    "Chọn ứng dụng nhạy cảm (${uiState.selectedPackages.size})"
                } else {
                    "Select sensitive apps (${uiState.selectedPackages.size})"
                },
                onClick = { showPickerDialog = true },
                leadingIcon = Icons.Filled.Apps,
                tintColor = palette.accentCyan,
                cornerRadius = 16.dp,
                minHeight = 48.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usb_debug_pick_apps_button")
            )
        }
    }

    if (showPickerDialog) {
        SensitiveAppsPickerDialog(
            isVietnamese = isVietnamese,
            installedApps = installedApps,
            selectedPackages = uiState.selectedPackages,
            onTogglePackage = onTogglePackage,
            onDismiss = { showPickerDialog = false }
        )
    }
}

@Composable
private fun PermissionStatusPill(
    label: String,
    granted: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val tint = if (granted) palette.statusGreen else palette.statusAmber
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SensitiveAppsPickerDialog(
    isVietnamese: Boolean,
    installedApps: List<InstalledAppInfo>,
    selectedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(installedApps, query, selectedPackages) {
        val q = query.trim()
        installedApps
            .filter { app ->
                !app.isSystemApp || selectedPackages.contains(app.packageName)
            }
            .filter { app ->
                q.isEmpty() ||
                    app.label.contains(q, ignoreCase = true) ||
                    app.packageName.contains(q, ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { selectedPackages.contains(it.packageName) }
                    .thenBy { it.label.lowercase() }
            )
    }

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        LiquidGlassModalCard(
            cornerRadius = 24.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isVietnamese) {
                            "Chọn app nhạy cảm (${selectedPackages.size})"
                        } else {
                            "Select sensitive apps (${selectedPackages.size})"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.otaTitleColor
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = if (isVietnamese) "Đóng" else "Close",
                            tint = palette.subtleText
                        )
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(if (isVietnamese) "Tìm app ngân hàng / eID..." else "Search banking / eID app...")
                    },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = LiquidModalDefaults.textFieldColors(palette),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_debug_picker_search")
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        val checked = selectedPackages.contains(app.packageName)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(LiquidModalDefaults.innerSurfaceColor(palette.isDark))
                                .border(
                                    1.dp,
                                    if (checked) palette.accentCyan.copy(alpha = 0.45f)
                                    else LiquidModalDefaults.innerBorderColor(palette.isDark),
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onTogglePackage(app.packageName) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onTogglePackage(app.packageName) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap,
                                    contentDescription = app.label,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = palette.subtleText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
