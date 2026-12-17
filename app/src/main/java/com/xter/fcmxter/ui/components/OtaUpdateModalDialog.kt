package com.xter.fcmxter.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily
import com.xter.fcmxter.update.OtaUpdateState
import java.util.Locale

private val InlineCodeHighlightColor = Color(0x2200B4D8)

/**
 * Parses GitHub Release Markdown notes into a styled [AnnotatedString]:
 * - Normalizes `\r\n` / `\r` line breaks and splits inline headings/numbered items onto clean paragraphs
 * - Converts `### ` headings into bold 15.sp section headers without raw `#` symbols
 * - Converts `- ` and `* ` bullets into indented `• ` bullets with clean wrapped alignment
 * - Formats `**bold**`, `*italic*`, and inline `` `code` `` spans with zero raw Markdown symbols left
 */
fun parseReleaseNotes(rawBody: String): AnnotatedString {
    val normalized = rawBody
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        // Ensure inline Markdown headings (e.g. "... ### Section") start on their own line
        .replace(Regex("([^\\n])\\s+(#{1,6}\\s+)"), "$1\n$2")
        // Ensure inline numbered list items (e.g. "...: 1. ...") start on their own line
        .replace(Regex("([.:])\\s+(\\d+\\.\\s+)"), "$1\n$2")
        .trim()

    if (normalized.isEmpty()) return AnnotatedString("")

    val rawLines = normalized.split('\n')
    val blocks = mutableListOf<String>()
    for (line in rawLines) {
        val trimmedEnd = line.trimEnd()
        if (trimmedEnd.isBlank()) {
            continue
        }
        blocks.add(trimmedEnd)
    }

    return buildAnnotatedString {
        blocks.forEachIndexed { index, rawLine ->
            if (index > 0) {
                // 6.sp spacer line creates ~6.dp vertical breathing room between items
                withStyle(SpanStyle(fontSize = 6.sp)) {
                    append("\n\n")
                }
            }

            val trimmed = rawLine.trimStart()
            val leadingSpaces = rawLine.length - trimmed.length

            when {
                // Markdown headings: #, ##, ###, ####
                trimmed.startsWith("#") && trimmed.dropWhile { it == '#' }.startsWith(" ") -> {
                    val headingText = trimmed.dropWhile { it == '#' }.trim()
                    withStyle(
                        ParagraphStyle(lineHeight = 22.sp)
                    ) {
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        ) {
                            appendInlineMarkdown(headingText)
                        }
                    }
                }

                // Bullet list items: - item or * item
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    val content = trimmed.substring(2).trimStart()
                    val isNested = leadingSpaces >= 2
                    val bulletPrefix = if (isNested) "   ◦  " else "•  "
                    val restIndent = if (isNested) 24.sp else 14.sp
                    val firstIndent = if (isNested) 8.sp else 0.sp

                    withStyle(
                        ParagraphStyle(
                            lineHeight = 20.sp,
                            textIndent = TextIndent(firstLine = firstIndent, restLine = restIndent)
                        )
                    ) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(bulletPrefix)
                        }
                        appendInlineMarkdown(content)
                    }
                }

                // Numbered list items: 1. item, 2. item, ...
                Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                    val match = Regex("^(\\d+\\.)\\s+(.*)$").find(trimmed)
                    val numberPrefix = match?.groupValues?.getOrNull(1) ?: ""
                    val content = match?.groupValues?.getOrNull(2) ?: trimmed
                    val isNested = leadingSpaces >= 2
                    val firstIndent = if (isNested) 8.sp else 0.sp
                    val restIndent = if (isNested) 24.sp else 16.sp

                    withStyle(
                        ParagraphStyle(
                            lineHeight = 20.sp,
                            textIndent = TextIndent(firstLine = firstIndent, restLine = restIndent)
                        )
                    ) {
                        if (isNested) append("  ")
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
                            append("$numberPrefix ")
                        }
                        appendInlineMarkdown(content)
                    }
                }

                // Normal text paragraph
                else -> {
                    withStyle(ParagraphStyle(lineHeight = 20.sp)) {
                        appendInlineMarkdown(trimmed)
                    }
                }
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String) {
    var i = 0
    val len = text.length
    while (i < len) {
        when {
            // 1. Inline `code`
            text[i] == '`' -> {
                val end = text.indexOf('`', startIndex = i + 1)
                if (end != -1) {
                    val codeContent = text.substring(i + 1, end)
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = InlineCodeHighlightColor,
                            fontWeight = FontWeight.Medium
                        )
                    ) {
                        append(codeContent)
                    }
                    i = end + 1
                } else {
                    // Unmatched backtick: strip raw symbol cleanly
                    i++
                }
            }

            // 2. **bold**
            text.startsWith("**", startIndex = i) -> {
                val end = text.indexOf("**", startIndex = i + 2)
                if (end != -1) {
                    val inner = text.substring(i + 2, end)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendInlineMarkdown(inner)
                    }
                    i = end + 2
                } else {
                    i += 2
                }
            }

            // 3. *italic*
            text[i] == '*' -> {
                val end = text.indexOf('*', startIndex = i + 1)
                if (end != -1 && end > i + 1) {
                    val inner = text.substring(i + 1, end)
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInlineMarkdown(inner)
                    }
                    i = end + 1
                } else {
                    i++
                }
            }

            // 4. Markdown link [label](url) -> render label cleanly
            text[i] == '[' -> {
                val closeBracket = text.indexOf(']', startIndex = i + 1)
                if (closeBracket != -1 &&
                    closeBracket + 1 < len &&
                    text[closeBracket + 1] == '('
                ) {
                    val closeParen = text.indexOf(')', startIndex = closeBracket + 2)
                    if (closeParen != -1) {
                        val label = text.substring(i + 1, closeBracket)
                        appendInlineMarkdown(label)
                        i = closeParen + 1
                        continue
                    }
                }
                append(text[i])
                i++
            }

            else -> {
                append(text[i])
                i++
            }
        }
    }
}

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
    val context = LocalContext.current
    val isDownloading = otaUpdateState is OtaUpdateState.Downloading

    val modalBorderBrush = remember(palette.isDark, palette.otaModalBorder, palette.accentMagenta) {
        if (palette.isDark) {
            Brush.linearGradient(
                colors = listOf(
                    palette.otaModalBorder,
                    palette.accentMagenta.copy(alpha = 0.45f)
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(palette.otaModalBorder, palette.otaModalBorder)
            )
        }
    }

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
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = palette.otaModalSurface,
                shape = RoundedCornerShape(28.dp),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .border(
                        width = 1.2.dp,
                        brush = modalBorderBrush,
                        shape = RoundedCornerShape(28.dp)
                    )
                    .testTag("ota_update_modal")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (otaUpdateState) {
                        is OtaUpdateState.UpdateAvailable -> {
                            val release = otaUpdateState.release
                            val parsedChangelog = remember(release.changelog) {
                                parseReleaseNotes(release.changelog)
                            }

                            ModalHeader(
                                iconTint = palette.accentCyan,
                                title = strings.updateAvailableTitle(release.tagName),
                                subtitle = "v${BuildConfig.VERSION_NAME} → ${release.tagName}"
                            )

                            if (parsedChangelog.text.isNotBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp, max = 230.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(palette.otaChangelogSurface)
                                        .border(
                                            width = 1.dp,
                                            color = palette.otaModalBorder.copy(
                                                alpha = if (palette.isDark) 0.4f else 0.85f
                                            ),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .verticalScroll(rememberScrollState())
                                        .padding(14.dp)
                                ) {
                                    Text(
                                        text = parsedChangelog,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            lineHeight = 20.sp
                                        ),
                                        color = palette.otaBodyColor,
                                        modifier = Modifier.testTag("ota_release_notes_text")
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
                                    border = BorderStroke(1.dp, palette.otaModalBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("ota_modal_cancel_button")
                                ) {
                                    Text(
                                        text = strings.updateCancelButton,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.otaBodyColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                GlowingPillButton(
                                    text = strings.updateDownloadButton,
                                    onClick = onDownload,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    fontSize = 14.sp,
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
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                color = palette.otaSubtitleColor
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, palette.otaModalBorder),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("ota_modal_close_button")
                                ) {
                                    Text(
                                        text = strings.closeLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.otaBodyColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        com.xter.fcmxter.update.GitHubUpdateManager.openBrowserDownload(
                                            context,
                                            otaUpdateState.release.apkDownloadUrl
                                        )
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, palette.accentCyan.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .testTag("ota_modal_browser_download_button")
                                ) {
                                    Text(
                                        text = strings.updateBrowserDownloadButton,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.accentCyan,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                GlowingPillButton(
                                    text = strings.updateInstallNowButton,
                                    onClick = onInstallNow,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                                    fontSize = 13.sp,
                                    accentBrush = Brush.horizontalGradient(
                                        listOf(palette.statusGreen, palette.accentCyan)
                                    ),
                                    modifier = Modifier
                                        .weight(1.1f)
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
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                                color = palette.statusAmber
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, palette.otaModalBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                ) {
                                    Text(
                                        text = strings.closeLabel,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.otaBodyColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                GlowingPillButton(
                                    text = strings.updateRetryButton,
                                    onClick = onRetryCheck,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                    fontSize = 14.sp,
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
                color = palette.otaTitleColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                fontWeight = FontWeight.Medium,
                color = palette.otaSubtitleColor
            )
        }
    }
}
