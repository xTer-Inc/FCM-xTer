package com.xter.fcmxter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.cloud.AccessControlResult
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.DeviceInboxMessage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.components.GlowingPillButton
import com.xter.fcmxter.ui.components.InboxBubble
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun AccessBlockedScreen(
    strings: AppStrings,
    accessResult: AccessControlResult,
    deviceId: String,
    deviceRegionModel: String = "",
    userEmail: String,
    isChecking: Boolean,
    deviceMessages: List<DeviceInboxMessage> = emptyList(),
    isSendingMessage: Boolean = false,
    onSendMessage: (String) -> Unit = {},
    onRecheckStatus: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val isBanned = accessResult.gateStatus == AccessGateStatus.BANNED
    val accentColor = if (isBanned) palette.statusRed else palette.statusAmber

    val title = if (isBanned) strings.gateBannedTitle else strings.gateDeletedPendingTitle
    val shortDeviceId = deviceId.trim().take(12).ifBlank { "unknown" }
    val message = when (accessResult.gateStatus) {
        AccessGateStatus.BANNED -> strings.gateBannedMessageWithId(shortDeviceId)
        AccessGateStatus.DELETED -> strings.gateDeletedMessage
        else -> strings.gatePendingMessage
    }

    var draftMessage by remember { mutableStateOf("") }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            LiquidGlassCard(
                cornerRadius = 28.dp,
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("access_blocked_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f))
                            .border(1.5.dp, accentColor.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isBanned) Icons.Filled.Block else Icons.Filled.HourglassTop,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = accentColor,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    if (accessResult.reason.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.10f))
                                .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = accessResult.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.subtleText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.glassFill)
                            .border(1.dp, palette.glassBorderMid.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (deviceRegionModel.isNotBlank()) {
                            Text(
                                text = deviceRegionModel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (userEmail.isNotBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.subtleText
                            )
                        }
                        if (deviceId.isNotBlank()) {
                            Text(
                                text = "${strings.gateDeviceIdLabel}: $deviceId",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = palette.accentCyan
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    GlowingPillButton(
                        text = strings.gateRecheckButton,
                        enabled = !isChecking,
                        onClick = onRecheckStatus,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gate_recheck_button")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LiquidGlassButton(
                        text = strings.gateSignOutButton,
                        onClick = onSignOut,
                        leadingIcon = Icons.AutoMirrored.Filled.Logout,
                        tintColor = palette.subtleText,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        borderColor = palette.glassBorderStart.copy(alpha = 0.45f),
                        cornerRadius = 24.dp,
                        minHeight = 50.dp,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gate_sign_out_button")
                    )
                }
            }

            if (!isBanned) {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pending_admin_inbox_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Forum,
                                contentDescription = strings.inboxSectionTitle,
                                tint = palette.accentCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.inboxSectionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.inboxSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }

                        if (deviceMessages.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                deviceMessages.forEach { msg ->
                                    InboxBubble(strings = strings, message = msg)
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draftMessage,
                                onValueChange = { draftMessage = it },
                                placeholder = {
                                    Text(
                                        text = strings.inboxMessageHint,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                maxLines = 3,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pending_inbox_input")
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val clean = draftMessage.trim()
                                    if (clean.isNotEmpty() && !isSendingMessage) {
                                        onSendMessage(clean)
                                        draftMessage = ""
                                    }
                                },
                                enabled = draftMessage.isNotBlank() && !isSendingMessage,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentCyan.copy(alpha = 0.20f))
                                    .testTag("pending_inbox_send_button")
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
