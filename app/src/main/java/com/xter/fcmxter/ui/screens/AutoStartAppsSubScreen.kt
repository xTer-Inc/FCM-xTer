package com.xter.fcmxter.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.InstalledAppInfo
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.HomeUiState
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun AutoStartAppsSubScreen(
    strings: AppStrings,
    homeState: HomeUiState,
    snapshot: DeviceProtectionSnapshot,
    selectedPackages: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onToggleShowSystemApps: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val milletPackages = remember(snapshot.rawMilletNoRestrict) {
        SystemProtectionHelper.parseMilletPackages(snapshot.rawMilletNoRestrict).toSet()
    }
    val effectiveSelectedCount = remember(homeState.apps, selectedPackages, milletPackages) {
        if (homeState.apps.isNotEmpty()) {
            homeState.apps.count { app ->
                selectedPackages.contains(app.packageName) || milletPackages.contains(app.packageName)
            }
        } else {
            (selectedPackages + milletPackages).size
        }
    }
    val filteredApps = remember(
        homeState.apps,
        homeState.searchQuery,
        homeState.showSystemApps
    ) {
        val query = homeState.searchQuery.trim()
        homeState.apps.filter { app ->
            val typeOk = homeState.showSystemApps || !app.isSystemApp
            val queryOk = query.isEmpty() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            typeOk && queryOk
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
                            .padding(bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassCircleBackButton(
                            onClick = onDismiss,
                            contentDescription = strings.backLabel,
                            testTag = "autostart_subpage_back_button"
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.autoStartSubPageTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.selectedAppsCount(effectiveSelectedCount),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentCyan
                            )
                        }
                    }

                    if (homeState.isLoadingApps) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "autostart_search_filter") {
                                LiquidGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 20.dp
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        OutlinedTextField(
                                            value = homeState.searchQuery,
                                            onValueChange = onSearchQueryChange,
                                            placeholder = {
                                                Text(
                                                    text = strings.searchAppsHint,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Filled.Search, contentDescription = strings.searchAppsHint)
                                            },
                                            trailingIcon = {
                                                if (homeState.searchQuery.isNotEmpty()) {
                                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                                        Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                                                    }
                                                }
                                            },
                                            singleLine = true,
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("app_search_input")
                                        )

                                        Spacer(modifier = Modifier.height(8.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FilterChip(
                                                selected = homeState.showSystemApps,
                                                onClick = onToggleShowSystemApps,
                                                label = {
                                                    Text(
                                                        text = if (homeState.showSystemApps) strings.filterAllApps else strings.filterUserApps,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = palette.accentCyan.copy(alpha = 0.25f),
                                                    selectedLabelColor = palette.accentCyan
                                                ),
                                                modifier = Modifier.testTag("filter_system_apps_chip")
                                            )

                                            Text(
                                                text = strings.selectedAppsCount(effectiveSelectedCount),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = palette.accentCyan
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredApps.isEmpty()) {
                                item(key = "autostart_empty_card") {
                                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Search,
                                                contentDescription = null,
                                                tint = palette.subtleText,
                                                modifier = Modifier.size(36.dp)
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = strings.noAppsFound,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = palette.subtleText
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(filteredApps, key = { it.packageName }) { app ->
                                    AutoStartAppItemRow(
                                        app = app,
                                        checked = selectedPackages.contains(app.packageName) ||
                                            milletPackages.contains(app.packageName),
                                        onToggle = { onTogglePackage(app.packageName) },
                                        onOpenDetails = { onOpenAppDetails(app.packageName) }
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

@Composable
private fun AutoStartAppItemRow(
    app: InstalledAppInfo,
    checked: Boolean,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        cornerRadius = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag("app_checkbox_${app.packageName}")
            )

            Spacer(modifier = Modifier.width(4.dp))

            if (app.iconBitmap != null) {
                Image(
                    bitmap = app.iconBitmap,
                    contentDescription = app.label,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.glassFillElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.label.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accentCyan
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onOpenDetails)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isSystemApp) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SYS",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = palette.subtleText,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.subtleText.copy(alpha = 0.15f))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = palette.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onOpenDetails,
                modifier = Modifier.testTag("app_details_button_${app.packageName}")
            ) {
                Icon(
                    imageVector = Icons.Filled.OpenInNew,
                    contentDescription = "Open App Details & Battery Settings",
                    tint = palette.accentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
