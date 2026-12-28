package com.xter.fcmxter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.translate.MlKitTranslateEngine
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidModalDefaults
import com.xter.fcmxter.ui.theme.LocalLiquidPalette

data class ToolUiState(
    val isFloatingBarRunning: Boolean = false,
    val isScreenTranslateRunning: Boolean = false,
    val isLiveSubtitleRunning: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val targetLangCode: String = "vi",
    val subtitleFontSizeSp: Float = 14f,
    val subtitleOpacity: Float = 0.88f,
    val isDownloadingModel: Boolean = false,
    val modelStatusLabel: String = "",
    val geminiContextActive: Boolean? = null,
    val geminiContextDetail: String = ""
)

@Composable
fun ToolScreen(
    uiState: ToolUiState,
    isVietnamese: Boolean = true,
    onToggleFloatingBar: (Boolean) -> Unit,
    onStartLiveSubtitle: () -> Unit,
    onStartScreenTranslate: () -> Unit,
    onOpenCameraTranslate: () -> Unit,
    onOpenConversationTranslate: () -> Unit,
    onSelectTargetLang: (String) -> Unit,
    onDownloadModels: () -> Unit,
    onSubtitleFontSizeChange: (Float) -> Unit,
    onSubtitleOpacityChange: (Float) -> Unit,
    onPinTranslateTile: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenVoiceInputSettings: () -> Unit,
    onCheckGeminiContext: () -> Unit = {},
    onOpenWeatherHub: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    var showLangPicker by remember { mutableStateOf(false) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val horizontalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val selectedLangLabel = remember(uiState.targetLangCode, isVietnamese) {
        MlKitTranslateEngine.displayName(uiState.targetLangCode, isVietnamese)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(horizontalInsets),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .testTag("tool_screen_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 112.dp + navBarBottom
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 0: Thời tiết & Lịch Việt Hub
            item(key = "tool_weather_hub") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenWeatherHub)
                        .testTag("tool_open_weather_hub")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 76.dp)
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.statusAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = "Thời tiết và Lịch Việt",
                                tint = palette.statusAmber,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Thời tiết & Lịch Việt",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.accentCyan.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "MỚI",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.accentCyan
                                    )
                                }
                            }
                            Text(
                                text = "Widget • Open-Meteo • Lịch Âm UTC+7 • Lịch của tôi",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Mở Thời tiết & Lịch Việt",
                            tint = palette.subtleText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Section 1: Floating Translation & Live Subtitle Bar
            item(key = "tool_floating_translate") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.accentCyan.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = "Dịch thuật",
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Thanh dịch & Phụ đề AI",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "100% miễn phí • ML Kit trên thiết bị",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.statusGreen
                                )
                            }
                            Switch(
                                checked = uiState.isFloatingBarRunning,
                                onCheckedChange = onToggleFloatingBar,
                                modifier = Modifier.testTag("tool_floating_bar_switch")
                            )
                        }

                        if (!uiState.hasOverlayPermission) {
                            LiquidGlassButton(
                                text = "Cấp quyền Hiển thị trên ứng dụng khác",
                                onClick = onOpenOverlaySettings,
                                leadingIcon = Icons.Rounded.OpenInNew,
                                tintColor = palette.statusAmber,
                                cornerRadius = 16.dp,
                                minHeight = 48.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tool_grant_overlay_button")
                            )
                        }

                        // Target Language Picker Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.glassFill)
                                .border(1.dp, palette.glassBorderMid.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .clickable { showLangPicker = true }
                                .defaultMinSize(minHeight = 52.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("tool_language_picker_row"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Ngôn ngữ dịch",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.subtleText
                                )
                                Text(
                                    text = "Tự nhận diện → $selectedLangLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Đổi",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.accentCyan
                            )
                        }

                        // 4 Quick-Action Buttons Grid (2x2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ToolQuickActionTile(
                                    icon = Icons.Rounded.GraphicEq,
                                    title = "Phụ đề AI",
                                    subtitle = if (uiState.isLiveSubtitleRunning) "Đang chạy" else "Âm thanh / Mic",
                                    isActive = uiState.isLiveSubtitleRunning,
                                    onClick = onStartLiveSubtitle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_action_live_subtitle")
                                )
                                ToolQuickActionTile(
                                    icon = Icons.Rounded.Screenshot,
                                    title = "Dịch màn hình",
                                    subtitle = if (uiState.isScreenTranslateRunning) "Đang chạy" else "Phụ đề trực tiếp",
                                    isActive = uiState.isScreenTranslateRunning,
                                    onClick = onStartScreenTranslate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_action_screen_translate")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ToolQuickActionTile(
                                    icon = Icons.Rounded.CameraAlt,
                                    title = "Dịch camera",
                                    subtitle = "Quét chữ trực tiếp",
                                    isActive = false,
                                    onClick = onOpenCameraTranslate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_action_camera_translate")
                                )
                                ToolQuickActionTile(
                                    icon = Icons.Rounded.Forum,
                                    title = "Hội thoại",
                                    subtitle = "Dịch 2 chiều",
                                    isActive = false,
                                    onClick = onOpenConversationTranslate,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tool_action_conversation_translate")
                                )
                            }
                        }

                        // Offline Model Status + Quick Settings Tile Pin
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassButton(
                                text = if (uiState.isDownloadingModel) "Đang tải…" else "Tải gói offline",
                                onClick = onDownloadModels,
                                leadingIcon = Icons.Rounded.Download,
                                enabled = !uiState.isDownloadingModel,
                                tintColor = palette.accentCyan,
                                cornerRadius = 16.dp,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tool_download_models_button")
                            )
                            LiquidGlassButton(
                                text = "Thêm ô Dịch QS",
                                onClick = onPinTranslateTile,
                                leadingIcon = Icons.Rounded.DashboardCustomize,
                                tintColor = palette.accentCyan,
                                cornerRadius = 16.dp,
                                minHeight = 48.dp,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tool_pin_qs_tile_button")
                            )
                        }

                        if (uiState.modelStatusLabel.isNotBlank() || uiState.isDownloadingModel) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (uiState.isDownloadingModel) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = palette.accentCyan
                                    )
                                }
                                Text(
                                    text = uiState.modelStatusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        // Subtitle Appearance Sliders
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.glassFill)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Cỡ chữ phụ đề: ${uiState.subtitleFontSizeSp.toInt()} sp",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = uiState.subtitleFontSizeSp,
                                onValueChange = onSubtitleFontSizeChange,
                                valueRange = 11f..22f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Độ đậm nền phụ đề: ${(uiState.subtitleOpacity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Slider(
                                value = uiState.subtitleOpacity,
                                onValueChange = onSubtitleOpacityChange,
                                valueRange = 0.45f..0.98f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Text(
                            text = "Mẹo: Thêm ô \"Dịch phụ đề xTer\" vào Trung tâm điều khiển (Quick Settings) để bật/tắt dịch phụ đề màn hình chỉ với 1 chạm.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.subtleText
                        )
                    }
                }
            }

            // Section 2: Gemini & Screen Context Card
            item(key = "tool_gemini_context") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    elevated = true,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF8B5CF6).copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "Gemini",
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Gemini & Bối cảnh màn hình",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Thiết lập cử chỉ vuốt góc mở Gemini trên ROM nội địa",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        val geminiActive = uiState.geminiContextActive == true
                        val badgeColor = if (geminiActive) palette.statusGreen else palette.statusAmber
                        val badgeBg = badgeColor.copy(alpha = if (palette.isDark) 0.18f else 0.14f)
                        val badgeBorder = badgeColor.copy(alpha = if (palette.isDark) 0.55f else 0.45f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(badgeBg)
                                .border(1.dp, badgeBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("tool_gemini_context_status_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (geminiActive) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = if (geminiActive) "Hoạt động bình thường" else "Đã bị hệ thống tắt",
                                tint = badgeColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (geminiActive) {
                                        "Hoạt động bình thường"
                                    } else {
                                        "Đã bị hệ thống tắt / Reset"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                                Text(
                                    text = uiState.geminiContextDetail.ifBlank {
                                        if (geminiActive) {
                                            "Trợ lý mặc định đang trỏ về Google."
                                        } else {
                                            "Hệ thống đang đặt None hoặc khác Google — hãy mở cài đặt để bật lại."
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                )
                            }
                        }

                        LiquidGlassButton(
                            text = "Kiểm tra trạng thái Gemini bối cảnh màn hình",
                            onClick = onCheckGeminiContext,
                            leadingIcon = Icons.Rounded.HealthAndSafety,
                            tintColor = badgeColor,
                            cornerRadius = 16.dp,
                            minHeight = 48.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tool_check_gemini_context_button")
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.glassFill)
                                .border(1.dp, palette.glassBorderMid.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val steps = listOf(
                                "1. Cài ứng dụng Google & Gemini từ CH Play và đăng nhập tài khoản Google.",
                                "2. Nhấn nút bên dưới để mở cài đặt Voice Input / Ứng dụng trợ lý số mặc định.",
                                "3. Chuyển mục Default Digital Assistant app từ \"None\" sang \"Google\".",
                                "4. Vuốt từ góc dưới trái hoặc phải màn hình hướng vào giữa để gọi Gemini đọc bối cảnh màn hình."
                            )
                            steps.forEach { step ->
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 19.sp
                                )
                            }
                        }

                        LiquidGlassButton(
                            text = "Mở cài đặt Bối cảnh màn hình (Voice Input / Default Assistant)",
                            onClick = onOpenVoiceInputSettings,
                            leadingIcon = Icons.Rounded.OpenInNew,
                            tintColor = palette.accentCyan,
                            cornerRadius = 16.dp,
                            minHeight = 52.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tool_open_voice_input_settings_button")
                        )
                    }
                }
            }
        }
    }

    if (showLangPicker) {
        val isDark = palette.isDark
        val titleColor = LiquidModalDefaults.titleColor(isDark)
        val subtitleColor = LiquidModalDefaults.subtitleColor(isDark)
        val accentColor = LiquidModalDefaults.selectedAccentColor(isDark)

        LiquidGlassModalDialog(
            onDismissRequest = { showLangPicker = false }
        ) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                borderWidth = 1.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("tool_language_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chọn ngôn ngữ đích",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor
                            )
                            Text(
                                text = "Tự nhận diện ngôn ngữ nguồn • ML Kit offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = subtitleColor
                            )
                        }
                        IconButton(
                            onClick = { showLangPicker = false },
                            modifier = Modifier.testTag("tool_language_picker_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Đóng",
                                tint = subtitleColor
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MlKitTranslateEngine.SUPPORTED_LANGUAGES.forEach { option ->
                            val selected = option.code.equals(uiState.targetLangCode, ignoreCase = true)
                            val rowBg = if (selected) {
                                LiquidModalDefaults.itemSelectedSurfaceColor(isDark)
                            } else {
                                LiquidModalDefaults.itemSurfaceColor(isDark)
                            }
                            val rowBorder = if (selected) {
                                accentColor.copy(alpha = 0.85f)
                            } else {
                                LiquidModalDefaults.innerBorderColor(isDark)
                            }
                            val rowText = if (selected) {
                                LiquidModalDefaults.selectedTextColor(isDark)
                            } else {
                                LiquidModalDefaults.itemTextColor(isDark)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(rowBg)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = rowBorder,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onSelectTargetLang(option.code)
                                        showLangPicker = false
                                    }
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("tool_lang_option_${option.code}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isVietnamese) option.labelVi else option.labelEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = rowText
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(accentColor.copy(alpha = 0.24f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Đã chọn",
                                            tint = accentColor,
                                            modifier = Modifier.size(16.dp)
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

@Composable
private fun ToolQuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val borderColor = if (isActive) {
        palette.statusGreen.copy(alpha = 0.75f)
    } else {
        palette.glassBorderMid.copy(alpha = 0.45f)
    }
    val bgColor = if (isActive) {
        palette.statusGreen.copy(alpha = 0.16f)
    } else {
        palette.glassFill
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 86.dp)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background((if (isActive) palette.statusGreen else palette.accentCyan).copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isActive) palette.statusGreen else palette.accentCyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) palette.statusGreen else palette.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
