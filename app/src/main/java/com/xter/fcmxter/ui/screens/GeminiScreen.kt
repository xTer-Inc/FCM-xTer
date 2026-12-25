package com.xter.fcmxter.ui.screens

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
import androidx.compose.material.icons.filled.AddToQueue
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.system.RomProfile
import com.xter.fcmxter.system.ChineseRomType
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.WirelessAdbPairingDialog
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

data class GeminiHubUiState(
    val circleToSearchEnabled: Boolean = false,
    val cornerSwipeEnabled: Boolean = false,
    val cornerOverlayBarEnabled: Boolean = false,
    val cornerOverlayBarRunning: Boolean = false,
    val assistantAutoRebindEnabled: Boolean = false,
    val currentAssistantValue: String = "none",
    val powerButtonOverrideEnabled: Boolean = false,
    val eventLogServiceRunning: Boolean = false,
    val shizukuRunning: Boolean = false,
    val shizukuGranted: Boolean = false,
    val writeSecureGranted: Boolean = false,
    val readLogsGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val usageStatsGranted: Boolean = false,
    val isRebindingAssistant: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeminiScreen(
    isVietnamese: Boolean,
    romProfile: RomProfile,
    uiState: GeminiHubUiState,
    onToggleCircleToSearch: (Boolean) -> Unit,
    onTriggerCircleToSearch: () -> Unit,
    onToggleCornerSwipe: (Boolean) -> Unit,
    onToggleCornerOverlayBar: (Boolean) -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onOpenOemGestureSettings: () -> Unit,
    onRunAssistantRebindNow: () -> Unit,
    onToggleAssistantAutoRebind: (Boolean) -> Unit,
    onOpenVoiceInputSettings: () -> Unit,
    onTogglePowerButtonOverride: (Boolean) -> Unit,
    onOpenPowerButtonSettings: () -> Unit,
    onAddGeminiTile: () -> Unit,
    onAddCircleTile: () -> Unit,
    onAddKeepAliveTile: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onGrantAllPermissionsViaShizuku: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenDeviceShieldTab: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    var showWirelessAdbDialog by remember { mutableStateOf(false) }

    val romLabel = when (romProfile.romType) {
        ChineseRomType.HYPEROS_MIUI -> "Xiaomi / HyperOS"
        ChineseRomType.ORIGINOS_FUNTOUCH -> "Vivo / iQOO / OriginOS"
        ChineseRomType.COLOROS_REALME -> "OPPO / OnePlus / Realme / ColorOS"
        ChineseRomType.GENERIC_ANDROID -> romProfile.oemDisplayName
    }

    val isAssistantReady = uiState.currentAssistantValue.contains("googlequicksearchbox", ignoreCase = true) ||
        uiState.currentAssistantValue.contains("bard", ignoreCase = true)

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
            // Hero Header Card
            item(key = "gemini_hero") {
                LiquidGlassCard(
                    elevated = true,
                    cornerRadius = 26.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_hero_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        palette.accentMagenta.copy(alpha = 0.24f),
                                        palette.accentCyan.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(palette.accentCyan.copy(alpha = 0.35f), palette.accentMagenta.copy(alpha = 0.45f))
                                        )
                                    )
                                    .border(1.2.dp, palette.accentCyan.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_gemini),
                                    contentDescription = "Gemini",
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isVietnamese) "Trung tâm Gemini & Trợ lý" else "Gemini & Assistant Hub",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$romLabel • v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = palette.accentCyan
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusBadge(
                                label = "Shizuku",
                                ok = uiState.shizukuGranted
                            )
                            StatusBadge(
                                label = "WRITE_SECURE",
                                ok = uiState.writeSecureGranted || uiState.shizukuGranted
                            )
                            StatusBadge(
                                label = "READ_LOGS",
                                ok = uiState.readLogsGranted
                            )
                            StatusBadge(
                                label = "Overlay",
                                ok = uiState.overlayGranted
                            )
                            StatusBadge(
                                label = "Usage",
                                ok = uiState.usageStatsGranted
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassButton(
                                text = if (uiState.shizukuGranted) {
                                    if (isVietnamese) "Tự cấp quyền Shizuku" else "Grant via Shizuku"
                                } else if (uiState.shizukuRunning) {
                                    if (isVietnamese) "Cho phép Shizuku" else "Allow Shizuku"
                                } else {
                                    if (isVietnamese) "Mở Shizuku" else "Open Shizuku"
                                },
                                onClick = {
                                    when {
                                        uiState.shizukuGranted -> onGrantAllPermissionsViaShizuku()
                                        uiState.shizukuRunning -> onRequestShizukuPermission()
                                        else -> onOpenShizukuApp()
                                    }
                                },
                                tintColor = if (uiState.shizukuGranted) palette.statusGreen else palette.accentCyan,
                                cornerRadius = 14.dp,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_shizuku_action_button")
                            )
                            LiquidGlassButton(
                                text = if (isVietnamese) "Pair Wireless ADB" else "Pair Wireless ADB",
                                onClick = { showWirelessAdbDialog = true },
                                leadingIcon = Icons.Filled.Wifi,
                                tintColor = palette.accentMagenta,
                                cornerRadius = 14.dp,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_wireless_adb_button")
                            )
                        }
                    }
                }
            }

            // 1. Circle to Search Card
            item(key = "gemini_circle_to_search") {
                FeatureGlassCard(
                    icon = null,
                    drawableIconRes = R.drawable.ic_search,
                    title = if (isVietnamese) "Circle to Search (Nhấn giữ thanh điều hướng)" else "Circle to Search (Hold nav handle)",
                    subtitle = if (isVietnamese) {
                        "Bật Khoanh tròn để tìm kiếm trên $romLabel bằng cách ghi khóa hệ thống hoặc mở cài đặt cử chỉ."
                    } else {
                        "Enable hold-to-search on $romLabel via system setting keys or OEM gesture settings."
                    },
                    checked = uiState.circleToSearchEnabled,
                    onCheckedChange = onToggleCircleToSearch,
                    switchTestTag = "gemini_circle_switch"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassButton(
                            text = if (isVietnamese) "Kích hoạt ngay" else "Trigger Now",
                            onClick = onTriggerCircleToSearch,
                            tintColor = palette.accentCyan,
                            cornerRadius = 14.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("gemini_circle_trigger_button")
                        )
                        LiquidGlassButton(
                            text = if (isVietnamese) "Cài đặt cử chỉ" else "Gesture Settings",
                            onClick = onOpenOemGestureSettings,
                            leadingIcon = Icons.Filled.Settings,
                            tintColor = palette.accentMagenta,
                            cornerRadius = 14.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 2. Corner Swipe Assistant Card
            item(key = "gemini_corner_swipe") {
                FeatureGlassCard(
                    icon = Icons.Filled.SwipeUp,
                    title = if (isVietnamese) "Vuốt góc màn hình gọi Gemini" else "Corner Swipe Assistant",
                    subtitle = if (isVietnamese) {
                        "Kích hoạt vuốt góc gọi trợ lý trên Xiaomi, Vivo/iQOO và OPPO/OnePlus/Realme. Có lớp phủ vô hình tùy chọn nếu ROM ẩn cử chỉ gốc."
                    } else {
                        "Enable corner swipe to Gemini on Xiaomi, Vivo/iQOO, and OPPO/OnePlus/Realme with an optional invisible overlay trigger."
                    },
                    checked = uiState.cornerSwipeEnabled,
                    onCheckedChange = onToggleCornerSwipe,
                    switchTestTag = "gemini_corner_swipe_switch"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isVietnamese) "Thanh phủ góc màn hình ẩn" else "Invisible Corner Overlay Bar",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.cornerOverlayBarRunning) {
                                    if (isVietnamese) "Đang chạy nền ở 2 góc dưới" else "Running on both bottom corners"
                                } else if (!uiState.overlayGranted) {
                                    if (isVietnamese) "Cần quyền Hiển thị trên ứng dụng khác" else "Requires Draw Over Other Apps"
                                } else {
                                    if (isVietnamese) "Sẵn sàng bật khi ROM ẩn cử chỉ gốc" else "Ready if ROM hides native swipe"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.cornerOverlayBarRunning) palette.statusGreen else palette.subtleText
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.cornerOverlayBarEnabled,
                            onCheckedChange = onToggleCornerOverlayBar,
                            modifier = Modifier.testTag("gemini_overlay_bar_switch")
                        )
                    }
                    if (!uiState.overlayGranted) {
                        LiquidGlassButton(
                            text = if (isVietnamese) "Cấp quyền Hiển thị trên app khác" else "Grant Overlay Permission",
                            onClick = onOpenOverlayPermission,
                            tintColor = palette.statusAmber,
                            cornerRadius = 14.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 3. Gemini Screen Context Auto-Fix Assistant Rebind Card
            item(key = "gemini_assistant_rebind") {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_rebind_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoFixHigh,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isVietnamese) "Gemini Bối cảnh trên màn hình" else "Gemini Screen Context Auto-Fix",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isVietnamese) {
                                        "Đặt lại trợ lý mặc định từ none → Google/Gemini để khôi phục 'Hỏi về màn hình này' sau khi khởi động lại."
                                    } else {
                                        "Resets default assistant from none → Google/Gemini so 'Ask about this screen' recovers after reboot."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    (if (isAssistantReady) palette.statusGreen else palette.statusAmber).copy(alpha = 0.14f)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isAssistantReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (isAssistantReady) palette.statusGreen else palette.statusAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = uiState.currentAssistantValue.ifBlank { "none" },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = if (isAssistantReady) palette.statusGreen else palette.statusAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isVietnamese) "Tự động re-bind sau khi khởi động" else "Auto re-bind after reboot",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = uiState.assistantAutoRebindEnabled,
                                onCheckedChange = onToggleAssistantAutoRebind,
                                modifier = Modifier.testTag("gemini_auto_rebind_switch")
                            )
                        }

                        GlowingPillButton(
                            text = if (uiState.isRebindingAssistant) {
                                if (isVietnamese) "Đang đặt lại none → Gemini..." else "Rebinding none → Gemini..."
                            } else {
                                if (isVietnamese) "Khôi phục bối cảnh ngay (none → Gemini)" else "Fix Screen Context Now (none → Gemini)"
                            },
                            enabled = !uiState.isRebindingAssistant,
                            onClick = onRunAssistantRebindNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gemini_rebind_now_button")
                        )

                        LiquidGlassButton(
                            text = if (isVietnamese) "Mở Cài đặt Trợ lý mặc định" else "Open Default Assistant Settings",
                            onClick = onOpenVoiceInputSettings,
                            tintColor = palette.accentCyan,
                            cornerRadius = 14.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // 4. Power Button Override Card
            item(key = "gemini_power_button") {
                FeatureGlassCard(
                    icon = Icons.Filled.PowerSettingsNew,
                    title = if (isVietnamese) "Nhấn giữ nút nguồn gọi Gemini" else "Power Button Override to Gemini",
                    subtitle = if (isVietnamese) {
                        "Theo dõi nhật ký hệ thống (READ_LOGS) để chuyển hướng thao tác gọi XiaoAi / HyperAI sang Gemini ngay lập tức."
                    } else {
                        "Watches system event logs (READ_LOGS) to redirect domestic HyperAI / XiaoAi power-button wake triggers straight to Gemini."
                    },
                    checked = uiState.powerButtonOverrideEnabled,
                    onCheckedChange = onTogglePowerButtonOverride,
                    switchTestTag = "gemini_power_override_switch"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(
                            label = if (uiState.eventLogServiceRunning) {
                                if (isVietnamese) "Đang lắng nghe" else "Watching"
                            } else {
                                if (isVietnamese) "Đã tạm dừng" else "Stopped"
                            },
                            ok = uiState.eventLogServiceRunning
                        )
                        StatusBadge(
                            label = "READ_LOGS",
                            ok = uiState.readLogsGranted
                        )
                    }
                    LiquidGlassButton(
                        text = if (isVietnamese) "Cài đặt Nút nguồn ROM" else "ROM Power Button Settings",
                        onClick = onOpenPowerButtonSettings,
                        leadingIcon = Icons.Filled.Settings,
                        tintColor = palette.accentCyan,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Quick Settings Tiles Shortcut Card
            item(key = "gemini_qs_tiles") {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_qs_tiles_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AddToQueue,
                                contentDescription = null,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isVietnamese) "Lối tắt Trung tâm điều khiển" else "Quick Settings Tiles",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isVietnamese) {
                                        "Thêm nhanh các ô Gemini, Circle to Search và FCM xTer Keep-Alive vào thanh thông báo."
                                    } else {
                                        "Pin Gemini, Circle to Search, and FCM xTer Keep-Alive tiles directly to your Control Center."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TileActionPill(
                                label = "Gemini",
                                iconRes = R.drawable.ic_gemini,
                                onClick = onAddGeminiTile,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_add_tile_gemini")
                            )
                            TileActionPill(
                                label = "Circle",
                                iconRes = R.drawable.ic_search,
                                onClick = onAddCircleTile,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_add_tile_circle")
                            )
                            TileActionPill(
                                label = "Keep-Alive",
                                iconRes = R.drawable.ic_stat_bell,
                                onClick = onAddKeepAliveTile,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("gemini_add_tile_keepalive")
                            )
                        }
                    }
                }
            }

            // Quick link to USB Debug Shield & Force Dark in Device tab
            item(key = "gemini_shield_shortcut") {
                LiquidGlassCard(
                    cornerRadius = 20.dp,
                    onClick = onOpenDeviceShieldTab,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gemini_open_shield_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Security,
                            contentDescription = null,
                            tint = palette.statusGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isVietnamese) "Ẩn USB Debug & Force Dark theo app" else "USB Debug Shield & Per-App Force Dark",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (isVietnamese) "Mở cấu hình chi tiết trong tab Thiết bị" else "Configure sensitive apps in the Device tab",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.subtleText
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWirelessAdbDialog) {
        WirelessAdbPairingDialog(
            isVietnamese = isVietnamese,
            onOpenShizuku = onOpenShizukuApp,
            onCopyToast = onShowMessage,
            onDismiss = { showWirelessAdbDialog = false }
        )
    }
}

@Composable
private fun FeatureGlassCard(
    icon: ImageVector?,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
    drawableIconRes: Int? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalLiquidPalette.current
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (drawableIconRes != null) {
                    Icon(
                        painter = painterResource(id = drawableIconRes),
                        contentDescription = title,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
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
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag(switchTestTag)
                )
            }
            content()
        }
    }
}

@Composable
private fun StatusBadge(
    label: String,
    ok: Boolean
) {
    val palette = LocalLiquidPalette.current
    val tint = if (ok) palette.statusGreen else palette.statusAmber
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontSize = 10.sp),
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun TileActionPill(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassFillElevated)
            .border(1.dp, palette.accentCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = label,
            tint = palette.accentCyan,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
