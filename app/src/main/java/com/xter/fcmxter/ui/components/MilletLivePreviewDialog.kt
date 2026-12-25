package com.xter.fcmxter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun MilletLivePreviewDialog(
    strings: AppStrings,
    rawMilletString: String,
    onCopyWhitelist: () -> Unit,
    onProtectNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val parsedEntries = remember(rawMilletString) {
        SystemProtectionHelper.parseMilletPackages(rawMilletString).toSet()
    }
    val allVerified = remember(parsedEntries) {
        SystemProtectionHelper.MANDATORY_CORE_MILLET_PACKAGES.all { parsedEntries.contains(it) }
    }

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        LiquidGlassModalCard(
            cornerRadius = 24.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.milletLivePreviewTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.otaTitleColor,
                    modifier = Modifier.testTag("millet_live_preview_title")
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SystemProtectionHelper.MANDATORY_CORE_MILLET_PACKAGES.forEach { pkg ->
                        val present = parsedEntries.contains(pkg)
                        val color = if (present) palette.statusGreen else palette.statusAmber
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(LiquidModalDefaults.innerSurfaceColor(palette.isDark))
                                .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (present) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = pkg,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = palette.otaTitleColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(LiquidModalDefaults.innerSurfaceColor(palette.isDark))
                            .border(
                                1.dp,
                                LiquidModalDefaults.innerBorderColor(palette.isDark),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(12.dp)
                    ) {
                        Text(
                            text = rawMilletString.ifBlank { strings.currentWhitelistEmpty },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = if (rawMilletString.isNotBlank()) {
                                palette.otaTitleColor
                            } else {
                                palette.subtleText
                            },
                            modifier = Modifier.testTag("millet_live_preview_raw_text")
                        )
                    }

                    if (!allVerified) {
                        Button(
                            onClick = onProtectNow,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("millet_preview_sync_now_button")
                        ) {
                            Text(text = strings.protectNowButton)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("millet_preview_close_button")
                    ) {
                        Text(text = strings.closeLabel, color = palette.otaSubtitleColor)
                    }
                    OutlinedButton(
                        onClick = onCopyWhitelist,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("millet_preview_copy_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = strings.copyButtonLabel)
                    }
                }
            }
        }
    }
}
