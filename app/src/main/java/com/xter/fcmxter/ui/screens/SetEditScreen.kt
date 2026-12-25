package com.xter.fcmxter.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.setedit.SettingItem
import com.xter.fcmxter.setedit.SettingTable
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.HomeUiState
import com.xter.fcmxter.ui.SetEditUiState
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidModalDefaults
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.ui.theme.MonoFontFamily

@Composable
fun SetEditScreen(
    strings: AppStrings,
    uiState: SetEditUiState,
    homeState: HomeUiState,
    snapshot: DeviceProtectionSnapshot,
    selectedPackages: Set<String>,
    onSearchAppsChange: (String) -> Unit,
    onToggleShowSystemApps: () -> Unit,
    onTogglePackage: (String) -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onSelectTable: (SettingTable) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenEditDialog: (SettingItem) -> Unit,
    onCloseEditDialog: () -> Unit,
    onOpenAddDialog: () -> Unit,
    onCloseAddDialog: () -> Unit,
    onSaveSetting: (SettingTable, String, String) -> Unit,
    onDeleteSetting: (SettingTable, String) -> Unit,
    onRefresh: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    var showAutoStartSubScreen by remember { mutableStateOf(false) }

    val filteredList = remember(uiState.settingsList, uiState.searchQuery) {
        val q = uiState.searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            uiState.settingsList
        } else {
            uiState.settingsList.filter {
                it.name.lowercase().contains(q) || it.value.lowercase().contains(q)
            }
        }
    }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 112.dp + navBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 0. Compact Auto-Start Whitelisted Apps Summary Card -> opens dedicated sub-page
                item(key = "setedit_autostart_summary") {
                    LiquidGlassCard(
                        elevated = true,
                        cornerRadius = 20.dp,
                        onClick = { showAutoStartSubScreen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setedit_autostart_summary_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentCyan.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Apps,
                                    contentDescription = strings.autoStartSummaryTitle,
                                    tint = palette.accentCyan,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.autoStartSummaryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val milletSet = remember(snapshot.rawMilletNoRestrict) {
                                    com.xter.fcmxter.system.SystemProtectionHelper
                                        .parseMilletPackages(snapshot.rawMilletNoRestrict)
                                        .toSet()
                                }
                                val effectiveSelectedCount = remember(homeState.apps, selectedPackages, milletSet) {
                                    if (homeState.apps.isNotEmpty()) {
                                        homeState.apps.count { app ->
                                            selectedPackages.contains(app.packageName) || milletSet.contains(app.packageName)
                                        }
                                    } else {
                                        (selectedPackages + milletSet).size
                                    }
                                }
                                Text(
                                    text = strings.autoStartSummarySubtitle(effectiveSelectedCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accentCyan
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = palette.subtleText,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 1. Table Selector & Permission Header
                item(key = "setedit_header") {
                    LiquidGlassCard(
                        elevated = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = null,
                                        tint = palette.accentCyan,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.setEditTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onRefresh,
                                    modifier = Modifier.testTag("setedit_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Refresh",
                                        tint = palette.accentCyan
                                    )
                                }
                            }

                            Text(
                                text = strings.setEditSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.subtleText
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            // Table Switcher Chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingTable.entries.forEach { table ->
                                    val isSelected = uiState.selectedTable == table
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectTable(table) },
                                        label = {
                                            Text(
                                                text = when (table) {
                                                    SettingTable.SYSTEM -> strings.tableSystem
                                                    SettingTable.GLOBAL -> strings.tableGlobal
                                                    SettingTable.SECURE -> strings.tableSecure
                                                },
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accentCyan.copy(alpha = 0.25f),
                                            selectedLabelColor = palette.accentCyan
                                        ),
                                        modifier = Modifier.testTag("table_chip_${table.name.lowercase()}")
                                    )
                                }
                            }

                            // Write Settings Permission Alert if needed
                            if (!uiState.writeSettingsGranted && uiState.selectedTable == SettingTable.SYSTEM) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.statusAmber.copy(alpha = 0.15f))
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = palette.statusAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.writeSettingsRequiredAlert,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(onClick = onRequestWriteSettings) {
                                        Text(strings.setupWriteSettingsButton, color = palette.accentCyan)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Search & Add Key Bar
                item(key = "setedit_search_bar") {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                placeholder = {
                                    Text(
                                        text = strings.setEditSearchHint,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (uiState.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChange("") }) {
                                            Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("setedit_search_input")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onOpenAddDialog,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accentCyan.copy(alpha = 0.3f),
                                        contentColor = palette.accentCyan
                                    ),
                                    modifier = Modifier.testTag("setedit_add_key_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.addNewKeyButton, style = MaterialTheme.typography.labelMedium)
                                }

                                Text(
                                    text = "${filteredList.size} keys",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.subtleText
                                )
                            }
                        }
                    }
                }

                // 3. Pinned MILLET_NO_RESTRICT_APP Card if System Table
                if (uiState.selectedTable == SettingTable.SYSTEM) {
                    val milletItem = uiState.settingsList.find { it.name == SystemProtectionHelper.MILLET_KEY }
                    item(key = "pinned_millet_card") {
                        LiquidGlassCard(
                            elevated = true,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    milletItem?.let { onOpenEditDialog(it) }
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.statusGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = SystemProtectionHelper.MILLET_KEY,
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                            fontWeight = FontWeight.Bold,
                                            color = palette.statusGreen
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = palette.accentCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = milletItem?.value.orEmpty().ifBlank { "Chưa có giá trị" },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 4. Settings List or Loading
                if (uiState.isLoading) {
                    item(key = "setedit_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (filteredList.isEmpty()) {
                    item(key = "setedit_empty") {
                        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = strings.noAppsFound,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.subtleText
                                )
                            }
                        }
                    }
                } else {
                    items(filteredList, key = { "${it.table.name}_${it.name}" }) { item ->
                        SettingItemRow(
                            item = item,
                            onClick = { onOpenEditDialog(item) }
                        )
                    }
                }

                // 5. Copyright Footer
                item(key = "setedit_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp, bottom = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.copyrightFooter,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                            modifier = Modifier.testTag("setedit_copyright_footer")
                        )
                    }
                }
            }
        }
    }

    // Edit Setting Dialog
    uiState.editingItem?.let { item ->
        EditSettingDialog(
            strings = strings,
            item = item,
            onDismiss = onCloseEditDialog,
            onSave = { newValue ->
                onSaveSetting(item.table, item.name, newValue)
            },
            onDelete = {
                onDeleteSetting(item.table, item.name)
            }
        )
    }

    // Add New Setting Dialog
    if (uiState.isAddDialogOpen) {
        AddSettingDialog(
            strings = strings,
            table = uiState.selectedTable,
            onDismiss = onCloseAddDialog,
            onAdd = { name, value ->
                onSaveSetting(uiState.selectedTable, name, value)
            }
        )
    }

    if (showAutoStartSubScreen) {
        AutoStartAppsSubScreen(
            strings = strings,
            homeState = homeState,
            snapshot = snapshot,
            selectedPackages = selectedPackages,
            onSearchQueryChange = onSearchAppsChange,
            onToggleShowSystemApps = onToggleShowSystemApps,
            onTogglePackage = onTogglePackage,
            onOpenAppDetails = onOpenAppDetails,
            onDismiss = { showAutoStartSubScreen = false }
        )
    }
}

@Composable
private fun SettingItemRow(
    item: SettingItem,
    onClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassCard(
        cornerRadius = 14.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("setting_row_${item.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.value.ifBlank { "(empty)" },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                    color = if (item.value.isBlank()) palette.subtleText else palette.accentCyan,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Edit",
                tint = palette.subtleText.copy(alpha = 0.6f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun EditSettingDialog(
    strings: AppStrings,
    item: SettingItem,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    var valueText by remember { mutableStateOf(item.value) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        LiquidGlassModalDialog(onDismissRequest = { confirmDelete = false }) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.deleteButton,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.otaTitleColor
                    )
                    Text(
                        text = "${strings.deleteKeyConfirm}\n\n${item.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.otaBodyColor
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { confirmDelete = false }) {
                            Text(strings.closeLabel, color = palette.otaSubtitleColor)
                        }
                        Button(
                            onClick = {
                                confirmDelete = false
                                onDelete()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(strings.deleteButton)
                        }
                    }
                }
            }
        }
    } else {
        LiquidGlassModalDialog(onDismissRequest = onDismiss) {
            LiquidGlassModalCard(
                cornerRadius = 24.dp,
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column {
                        Text(
                            text = strings.editValueTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.otaTitleColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${item.table.title} • ${item.name}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = palette.accentCyan
                        )
                    }
                    OutlinedTextField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = { Text(strings.keyValueLabel) },
                        shape = RoundedCornerShape(14.dp),
                        colors = LiquidModalDefaults.textFieldColors(palette),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(strings.deleteButton)
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = onDismiss) {
                                Text(strings.closeLabel, color = palette.otaSubtitleColor)
                            }
                            Button(
                                onClick = { onSave(valueText) },
                                modifier = Modifier.testTag("save_setting_button")
                            ) {
                                Text(strings.saveButton)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSettingDialog(
    strings: AppStrings,
    table: SettingTable,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    val palette = LocalLiquidPalette.current
    var nameText by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    val fieldColors = LiquidModalDefaults.textFieldColors(palette)

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        LiquidGlassModalCard(
            cornerRadius = 24.dp,
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = strings.addKeyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.otaTitleColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Bảng ${table.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accentCyan
                    )
                }
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text(strings.keyNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_setting_name_input")
                )
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it },
                    label = { Text(strings.keyValueLabel) },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_setting_value_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(strings.closeLabel, color = palette.otaSubtitleColor)
                    }
                    Button(
                        onClick = {
                            if (nameText.isNotBlank()) {
                                onAdd(nameText.trim(), valueText)
                            }
                        },
                        enabled = nameText.isNotBlank(),
                        modifier = Modifier.testTag("confirm_add_setting_button")
                    ) {
                        Text(strings.saveButton)
                    }
                }
            }
        }
    }
}
