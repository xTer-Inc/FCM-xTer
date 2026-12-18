package com.xter.fcmxter.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.cloud.AppAnnouncement
import com.xter.fcmxter.cloud.DeviceInboxMessage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationCenterSheet(
    strings: AppStrings,
    announcements: List<AppAnnouncement>,
    deviceMessages: List<DeviceInboxMessage>,
    unreadAnnouncementsCount: Int,
    unreadDeviceMessagesCount: Int,
    isSendingMessage: Boolean,
    initialTabIndex: Int = 0,
    onMarkAnnouncementsRead: () -> Unit,
    onMarkDeviceMessagesRead: () -> Unit,
    onSendDeviceMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    var selectedTab by remember { mutableIntStateOf(initialTabIndex.coerceIn(0, 1)) }
    var draftText by remember { mutableStateOf("") }

    LaunchedEffect(selectedTab, announcements.size, deviceMessages.size) {
        if (selectedTab == 0) {
            onMarkAnnouncementsRead()
        } else {
            onMarkDeviceMessagesRead()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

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
                    // Header with iOS 27 Liquid Glass Circular Back Button at top-left
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleBackButton(
                            onClick = onDismiss,
                            contentDescription = strings.backLabel,
                            testTag = "notifications_back_button"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = strings.notificationsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Two-tab Liquid Glass Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.glassFill)
                            .border(1.dp, palette.glassBorderMid.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        NotificationTabPill(
                            label = strings.notificationsTabGlobal,
                            unreadCount = unreadAnnouncementsCount,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notifications_tab_general")
                        )
                        NotificationTabPill(
                            label = strings.notificationsTabMine,
                            unreadCount = unreadDeviceMessagesCount,
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("notifications_tab_mine")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (selectedTab == 0) {
                        if (announcements.isEmpty()) {
                            EmptyNotificationPlaceholder(
                                icon = Icons.Filled.Campaign,
                                message = strings.notificationsEmptyGlobal,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(announcements, key = { it.id }) { item ->
                                    AnnouncementCard(item = item)
                                }
                            }
                        }
                    } else {
                        val canReply = deviceMessages.lastOrNull()?.canReply ?: true

                        if (deviceMessages.isEmpty()) {
                            EmptyNotificationPlaceholder(
                                icon = Icons.Filled.ChatBubbleOutline,
                                message = strings.notificationsEmptyMine,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(deviceMessages, key = { it.id }) { msg ->
                                    InboxBubble(strings = strings, message = msg)
                                }
                            }
                        }

                        if (canReply) {
                            Spacer(modifier = Modifier.height(8.dp))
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
                                            .testTag("inbox_reply_input")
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
                                            .testTag("inbox_reply_send_button")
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
}

@Composable
private fun NotificationTabPill(
    label: String,
    unreadCount: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                palette.accentCyan.copy(alpha = 0.30f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
            )
        )
    } else {
        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bgBrush)
            .then(
                if (selected) {
                    Modifier.border(
                        1.dp,
                        palette.accentCyan.copy(alpha = 0.55f),
                        RoundedCornerShape(18.dp)
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else palette.subtleText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (unreadCount > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(palette.statusRed)
                )
            }
        }
    }
}

@Composable
private fun EmptyNotificationPlaceholder(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accentCyan,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.subtleText,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AnnouncementCard(item: AppAnnouncement) {
    val palette = LocalLiquidPalette.current
    val timeLabel = remember(item.createdAtMs) {
        formatShortTimestamp(item.createdAtMs)
    }

    LiquidGlassCard(
        elevated = true,
        cornerRadius = 20.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = palette.accentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.title.ifBlank { item.senderName },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (timeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.subtleText
                    )
                }
            }
            if (item.body.isNotBlank()) {
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }
            if (item.senderName.isNotBlank()) {
                Text(
                    text = "— ${item.senderName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accentCyan
                )
            }
        }
    }
}

@Composable
fun InboxBubble(
    strings: AppStrings,
    message: DeviceInboxMessage
) {
    val palette = LocalLiquidPalette.current
    val isFromAdmin = message.isFromAdmin
    val timeLabel = remember(message.createdAtMs) {
        formatShortTimestamp(message.createdAtMs)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isFromAdmin) Arrangement.Start else Arrangement.End
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (isFromAdmin) {
                        palette.glassFillElevated
                    } else {
                        palette.accentCyan.copy(alpha = if (palette.isDark) 0.22f else 0.16f)
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (isFromAdmin) {
                        palette.glassBorderMid.copy(alpha = 0.55f)
                    } else {
                        palette.accentCyan.copy(alpha = 0.45f)
                    },
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isFromAdmin) {
                        message.senderName.ifBlank { strings.inboxSenderAdmin }
                    } else {
                        strings.inboxSenderYou
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isFromAdmin) palette.statusGreen else palette.accentCyan
                )
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.subtleText
                    )
                }
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

private fun formatShortTimestamp(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(Date(ms))
    }.getOrDefault("")
}
