package com.xter.fcmxter.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.cloud.AppAnnouncement
import com.xter.fcmxter.cloud.DeviceInboxMessage
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.FCMZeroTheme
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.delay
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
    isDarkTheme: Boolean = LocalLiquidPalette.current.isDark,
    initialTabIndex: Int = 0,
    onMarkAnnouncementsRead: () -> Unit,
    onMarkDeviceMessagesRead: () -> Unit,
    onSendDeviceMessage: (String) -> Unit,
    onVisibleTabChanged: (isOpen: Boolean, activeTab: Int) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    var selectedTab by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, 1)) }
    var draftText by remember { mutableStateOf("") }
    val messagesListState = rememberLazyListState()
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val lastMessageId = deviceMessages.lastOrNull()?.id

    LaunchedEffect(selectedTab) {
        onVisibleTabChanged(true, selectedTab)
    }

    DisposableEffect(Unit) {
        onDispose {
            onVisibleTabChanged(false, selectedTab)
        }
    }

    LaunchedEffect(selectedTab, announcements.size, deviceMessages.size) {
        if (selectedTab == 0) {
            onMarkAnnouncementsRead()
        } else {
            onMarkDeviceMessagesRead()
        }
    }

    // Smooth auto-scroll to newest message on send, receive, or switching to private inbox tab
    LaunchedEffect(selectedTab, deviceMessages.size, lastMessageId) {
        if (selectedTab == 1 && deviceMessages.isNotEmpty()) {
            messagesListState.animateScrollToItem(deviceMessages.lastIndex)
        }
    }

    // Debounced auto-scroll when the software keyboard finishes opening so the latest message stays visible
    LaunchedEffect(selectedTab, imeBottomPx) {
        if (selectedTab == 1 && imeBottomPx > 0 && deviceMessages.isNotEmpty()) {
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
        // Applied exactly ONCE at the bottom to prevent double IME gap across all ROMs & keyboards
        val bottomInsets = WindowInsets.ime
            .union(WindowInsets.navigationBars)
            .only(WindowInsetsSides.Bottom)

        BackHandler(onBack = onDismiss)

        // Render directly inside MainActivity's edge-to-edge window (no Dialog softInputMode conflicts)
        LiquidMeshBackground(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures {}
                }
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
                    // Header with iOS 27 Liquid Glass Circular Back Button at top-left
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 12.dp),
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
                            color = primaryTextColor,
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
                                modifier = Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(bottomInsets)
                                    .padding(bottom = 12.dp)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .windowInsetsPadding(bottomInsets),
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
                                modifier = Modifier
                                    .weight(1f)
                                    .then(
                                        if (!canReply) Modifier.windowInsetsPadding(bottomInsets) else Modifier
                                    )
                            )
                        } else {
                            LazyColumn(
                                state = messagesListState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .then(
                                        if (!canReply) Modifier.windowInsetsPadding(bottomInsets) else Modifier
                                    ),
                                contentPadding = PaddingValues(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(deviceMessages, key = { it.id }) { msg ->
                                    InboxBubble(strings = strings, message = msg)
                                }
                            }
                        }

                        if (canReply) {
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
    val activeTextColor = if (palette.isDark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val inactiveTextColor = if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                palette.accentCyan.copy(alpha = if (palette.isDark) 0.34f else 0.22f),
                MaterialTheme.colorScheme.primary.copy(alpha = if (palette.isDark) 0.26f else 0.16f)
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
                color = if (selected) activeTextColor else inactiveTextColor,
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
    val secondaryTextColor = if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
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
                    color = secondaryTextColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun AnnouncementCard(item: AppAnnouncement) {
    val palette = LocalLiquidPalette.current
    val titleColor = if (palette.isDark) Color(0xFFFFFFFF) else Color(0xFF0F172A)
    val bodyColor = if (palette.isDark) Color(0xFFF1F5F9) else Color(0xFF1E293B)
    val timestampColor = if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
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
                        color = titleColor
                    )
                }
                if (timeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = timestampColor
                    )
                }
            }
            if (item.body.isNotBlank()) {
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = bodyColor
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
    val messageBodyColor = if (palette.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val timestampColor = if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val bubbleSurface = if (isFromAdmin) {
        if (palette.isDark) Color(0xCC18234C) else Color(0xEBFFFFFF)
    } else {
        if (palette.isDark) Color(0xCC0D3558) else Color(0xE6E0F2FE)
    }
    val bubbleBorder = if (isFromAdmin) {
        palette.glassBorderMid.copy(alpha = if (palette.isDark) 0.55f else 0.70f)
    } else {
        palette.accentCyan.copy(alpha = if (palette.isDark) 0.60f else 0.55f)
    }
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
                .background(bubbleSurface)
                .border(
                    width = 1.dp,
                    color = bubbleBorder,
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
                        color = timestampColor
                    )
                }
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = messageBodyColor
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
