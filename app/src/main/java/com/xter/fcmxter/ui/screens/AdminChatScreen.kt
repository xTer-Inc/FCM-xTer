package com.xter.fcmxter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.cloud.DeviceInboxMessage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.components.InboxBubble
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.theme.FCMZeroTheme
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.delay

/**
 * Full-screen real-time private chat with Admin (`device_messages/{deviceId}/messages`),
 * opened from Profile -> "Chat với Admin". Single bottom inset keeps input flush above keyboard.
 */
@Composable
fun AdminChatScreen(
    strings: AppStrings,
    deviceMessages: List<DeviceInboxMessage>,
    isSendingMessage: Boolean,
    isDarkTheme: Boolean = LocalLiquidPalette.current.isDark,
    onMarkDeviceMessagesRead: () -> Unit,
    onSendDeviceMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    val messagesListState = rememberLazyListState()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val lastMessageId = deviceMessages.lastOrNull()?.id

    LaunchedEffect(deviceMessages.size) {
        onMarkDeviceMessagesRead()
    }

    LaunchedEffect(deviceMessages.size, lastMessageId) {
        if (deviceMessages.isNotEmpty()) {
            messagesListState.animateScrollToItem(deviceMessages.lastIndex)
        }
    }

    LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0 && deviceMessages.isNotEmpty()) {
            delay(80L)
            messagesListState.animateScrollToItem(deviceMessages.lastIndex)
        }
    }

    FCMZeroTheme(darkTheme = isDarkTheme) {
        val palette = LocalLiquidPalette.current
        val primaryTextColor = if (palette.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        val secondaryTextColor = if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
        val placeholderColor = if (palette.isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

        val topInsets = WindowInsets.statusBars
            .union(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Top)
        val horizontalInsets = WindowInsets.displayCutout
            .union(WindowInsets.navigationBars)
            .only(WindowInsetsSides.Horizontal)
        val bottomInsets = WindowInsets.ime
            .union(WindowInsets.navigationBars)
            .only(WindowInsetsSides.Bottom)

        BackHandler(onBack = onBack)

        LiquidMeshBackground(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures {} }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(topInsets)
                    .windowInsetsPadding(horizontalInsets)
                    .padding(horizontal = 16.dp),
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
                            .padding(top = 10.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleBackButton(
                            onClick = onBack,
                            contentDescription = strings.backLabel,
                            testTag = "admin_chat_back_button"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.profileHubAdminChatTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = primaryTextColor
                            )
                            Text(
                                text = strings.inboxSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = secondaryTextColor
                            )
                        }
                    }

                    if (deviceMessages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = palette.accentCyan,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Bắt đầu cuộc trò chuyện trực tiếp với Admin bên dưới.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = secondaryTextColor,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = messagesListState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(deviceMessages, key = { it.id }) { msg ->
                                InboxBubble(strings = strings, message = msg)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(bottomInsets)
                            .padding(top = 6.dp, bottom = 6.dp)
                    ) {
                        LiquidGlassCard(
                            cornerRadius = 22.dp,
                            elevated = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = draftText,
                                    onValueChange = { draftText = it },
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = primaryTextColor),
                                    placeholder = {
                                        Text(
                                            text = strings.inboxMessageHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = placeholderColor
                                        )
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = primaryTextColor,
                                        unfocusedTextColor = primaryTextColor,
                                        cursorColor = palette.accentCyan,
                                        focusedPlaceholderColor = placeholderColor,
                                        unfocusedPlaceholderColor = placeholderColor,
                                        focusedBorderColor = palette.accentCyan,
                                        unfocusedBorderColor = secondaryTextColor.copy(alpha = 0.35f),
                                        focusedContainerColor = if (palette.isDark) Color(0x330B132B) else Color(0xB3FFFFFF),
                                        unfocusedContainerColor = if (palette.isDark) Color(0x260B132B) else Color(0x88FFFFFF)
                                    ),
                                    maxLines = 3,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("admin_chat_input")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        val clean = draftText.trim()
                                        if (clean.isNotEmpty() && !isSendingMessage) {
                                            onSendDeviceMessage(clean)
                                            draftText = ""
                                        }
                                    },
                                    enabled = draftText.isNotBlank() && !isSendingMessage,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(palette.accentCyan.copy(alpha = 0.20f))
                                        .testTag("admin_chat_send_button")
                                ) {
                                    if (isSendingMessage) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = palette.accentCyan
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = strings.inboxSendButton,
                                            tint = palette.accentCyan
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
