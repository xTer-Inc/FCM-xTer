package com.xter.fcmxter.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xter.fcmxter.service.AdbPairingService
import com.xter.fcmxter.system.ShizukuShellHelper
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun WirelessAdbPairingDialog(
    isVietnamese: Boolean,
    onOpenShizuku: () -> Unit,
    onCopyToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLiquidPalette.current
    val discovery by AdbPairingService.discoveryState.collectAsStateWithLifecycle()

    var portInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }

    DisposableEffect(Unit) {
        AdbPairingService.startDiscovery(context)
        onDispose {
            AdbPairingService.stopDiscovery(context)
        }
    }

    LaunchedEffect(discovery.pairingPort) {
        if (discovery.pairingPort > 0 && portInput.isBlank()) {
            portInput = discovery.pairingPort.toString()
        }
    }

    val host = discovery.pairingHost.ifBlank { "127.0.0.1" }
    val pairCommand = remember(host, portInput, codeInput) {
        val port = portInput.trim().ifBlank { "<PORT>" }
        val code = codeInput.trim().ifBlank { "<CODE>" }
        "adb pair $host:$port $code"
    }
    val grantCommand = remember(context.packageName) {
        ShizukuShellHelper.buildAdbSelfGrantCommand(context.packageName)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassCard(
            elevated = true,
            cornerRadius = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .testTag("wireless_adb_pairing_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = null,
                            tint = palette.accentCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isVietnamese) "Ghép nối Wireless ADB" else "Wireless ADB Pairing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = if (isVietnamese) "Đóng" else "Close",
                            tint = palette.subtleText
                        )
                    }
                }

                Text(
                    text = if (isVietnamese) {
                        "Mở Tùy chọn nhà phát triển → Gỡ lỗi không dây → Ghép nối bằng mã. FCM xTer tự dò cổng mDNS trên thiết bị để bạn ghép nối hoặc cấp quyền qua Shizuku nhanh chóng."
                    } else {
                        "Open Developer Options → Wireless Debugging → Pair with pairing code. FCM xTer auto-discovers the local mDNS endpoint for fast pairing or Shizuku setup."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subtleText
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.accentCyan.copy(alpha = 0.12f))
                        .border(1.dp, palette.accentCyan.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = discovery.statusMessage.ifBlank {
                            if (isVietnamese) "Đang lắng nghe dịch vụ Gỡ lỗi không dây..." else "Listening for Wireless Debugging..."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = palette.accentCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = portInput,
                        onValueChange = { portInput = it.filter { ch -> ch.isDigit() }.take(5) },
                        label = { Text(if (isVietnamese) "Cổng ghép nối" else "Pairing Port") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wireless_adb_port_input")
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text(if (isVietnamese) "Mã 6 số" else "6-digit Code") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wireless_adb_code_input")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = pairCommand,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = grantCommand,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = palette.subtleText
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassButton(
                        text = if (isVietnamese) "Sao chép lệnh pair" else "Copy pair cmd",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("adb_pair", pairCommand))
                            onCopyToast(if (isVietnamese) "Đã sao chép lệnh adb pair" else "Copied adb pair command")
                        },
                        leadingIcon = Icons.Filled.ContentCopy,
                        tintColor = palette.accentCyan,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = if (isVietnamese) "Sao chép cấp quyền" else "Copy grant cmd",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("adb_grant", grantCommand))
                            onCopyToast(if (isVietnamese) "Đã sao chép lệnh cấp quyền" else "Copied grant command")
                        },
                        leadingIcon = Icons.Filled.ContentCopy,
                        tintColor = palette.accentMagenta,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassButton(
                        text = if (isVietnamese) "Mở Gỡ lỗi không dây" else "Open Wireless Debug",
                        onClick = { ShizukuShellHelper.openWirelessDebuggingSettings(context) },
                        leadingIcon = Icons.Filled.Settings,
                        tintColor = palette.accentCyan,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = if (isVietnamese) "Mở Shizuku" else "Open Shizuku",
                        onClick = onOpenShizuku,
                        tintColor = palette.statusGreen,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}
