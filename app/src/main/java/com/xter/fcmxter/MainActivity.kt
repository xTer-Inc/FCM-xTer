package com.xter.fcmxter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.ui.FcmZeroViewModel
import com.xter.fcmxter.ui.MainTab
import com.xter.fcmxter.ui.components.LanguagePickerDialog
import com.xter.fcmxter.ui.components.LiquidGlassBottomBar
import com.xter.fcmxter.ui.components.LiquidGlassTopBar
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.getAppStrings
import com.xter.fcmxter.ui.resolveLanguage
import com.xter.fcmxter.ui.screens.DeviceScreen
import com.xter.fcmxter.ui.screens.DonateScreen
import com.xter.fcmxter.ui.screens.HomeScreen
import com.xter.fcmxter.ui.screens.SetEditScreen
import com.xter.fcmxter.ui.theme.FCMZeroTheme
import com.xter.fcmxter.update.OtaUpdateState
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: FcmZeroViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FcmZeroApp(viewModel = viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
fun FcmZeroApp(
    viewModel: FcmZeroViewModel
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val setEditState by viewModel.setEditState.collectAsStateWithLifecycle()
    val snapshot by viewModel.protectionSnapshot.collectAsStateWithLifecycle()
    val otaUpdateState by viewModel.otaUpdateState.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val isVietnamRegion by viewModel.isVietnamRegion.collectAsStateWithLifecycle()

    val currentLang = remember(prefs.appLanguage) { resolveLanguage(prefs.appLanguage) }
    val strings = remember(currentLang) { getAppStrings(currentLang) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    var showLanguagePicker by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != MainTab.Home) {
        viewModel.selectTab(MainTab.Home)
    }

    FCMZeroTheme(darkTheme = prefs.isDarkTheme) {
        LiquidMeshBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = 84.dp)
                    )
                }
            ) { _ ->
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        LiquidGlassTopBar(
                            strings = strings,
                            appLanguage = currentLang,
                            isDarkTheme = prefs.isDarkTheme,
                            onToggleLanguage = { showLanguagePicker = true },
                            onToggleTheme = viewModel::toggleTheme
                        )

                        Crossfade(
                            targetState = currentTab,
                            modifier = Modifier.weight(1f),
                            label = "main_tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                MainTab.Home -> HomeScreen(
                                    strings = strings,
                                    homeState = homeState,
                                    snapshot = snapshot,
                                    selectedPackages = prefs.selectedPackages,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onToggleShowSystemApps = viewModel::toggleShowSystemApps,
                                    onTogglePackage = viewModel::togglePackage,
                                    onLaunchFcmDiagnostics = viewModel::launchFcmDiagnostics,
                                    onOpenGmsBatterySettings = viewModel::openGmsBatterySettings,
                                    onOpenAppDetails = viewModel::openAppDetails,
                                    onRequestWriteSettings = viewModel::openManageWriteSettings,
                                    onRequestIgnoreBattery = viewModel::requestIgnoreBatteryOptimizations
                                )
                                MainTab.SetEdit -> SetEditScreen(
                                    strings = strings,
                                    uiState = setEditState,
                                    onSelectTable = viewModel::selectSetEditTable,
                                    onSearchQueryChange = viewModel::updateSetEditSearch,
                                    onOpenEditDialog = viewModel::openEditSettingDialog,
                                    onCloseEditDialog = viewModel::closeEditSettingDialog,
                                    onOpenAddDialog = viewModel::openAddSettingDialog,
                                    onCloseAddDialog = viewModel::closeAddSettingDialog,
                                    onSaveSetting = viewModel::saveSetting,
                                    onDeleteSetting = viewModel::deleteSetting,
                                    onRefresh = viewModel::loadSettingsForCurrentTable,
                                    onRequestWriteSettings = viewModel::openManageWriteSettings
                                )
                                MainTab.Device -> DeviceScreen(
                                    strings = strings,
                                    snapshot = snapshot,
                                    otaUpdateState = otaUpdateState,
                                    onProtectNow = viewModel::enforceProtectionNow,
                                    onOpenMiuiAutostart = {
                                        SystemProtectionHelper.openMiuiAutostartSettings(context)
                                    },
                                    onToggleAutoProtection = viewModel::toggleAutoProtection,
                                    onTogglePersistentNotification = viewModel::togglePersistentNotification,
                                    onWakeFcmNow = viewModel::launchFcmDiagnostics,
                                    onOpenFcmDiagnostics = viewModel::launchFcmDiagnostics,
                                    onOpenGmsBatterySettings = viewModel::openGmsBatterySettings,
                                    onCopyWhitelist = viewModel::copyMilletWhitelistToClipboard,
                                    onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                                    onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                    onInstallDownloadedApk = viewModel::installDownloadedApk
                                )
                                MainTab.Donate -> DonateScreen(
                                    strings = strings,
                                    onSaveQrToGallery = viewModel::saveDonateQrToGallery,
                                    onShowMessage = { msg ->
                                        coroutineScope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    LiquidGlassBottomBar(
                        currentTab = currentTab,
                        showDonateTab = isVietnamRegion || prefs.previewDonateTab,
                        strings = strings,
                        onSelectTab = viewModel::selectTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }

    if (showLanguagePicker) {
        LanguagePickerDialog(
            strings = strings,
            currentLanguageCode = currentLang.code,
            onSelectLanguage = { lang ->
                viewModel.setAppLanguage(lang)
            },
            onDismiss = { showLanguagePicker = false }
        )
    }

    if (showUpdateDialog) {
        when (val state = otaUpdateState) {
            is OtaUpdateState.UpdateAvailable -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateDialog,
                    title = {
                        Text(
                            text = strings.updateAvailableTitle(state.release.tagName),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = strings.updateCurrentVersionLabel(BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (state.release.changelog.isNotBlank()) {
                                Text(
                                    text = state.release.changelog,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 8,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    confirmButton = {
                        Button(onClick = viewModel::downloadAndInstallUpdate) {
                            Text(strings.updateDownloadInstallButton)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissUpdateDialog) {
                            Text(strings.updateLaterButton)
                        }
                    }
                )
            }
            is OtaUpdateState.Downloading -> {
                val pct = (state.progress * 100f).toInt().coerceIn(0, 100)
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text(strings.updateSectionTitle) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(strings.updateDownloadingLabel(pct))
                            LinearProgressIndicator(
                                progress = { state.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    },
                    confirmButton = {}
                )
            }
            is OtaUpdateState.ReadyToInstall -> {
                AlertDialog(
                    onDismissRequest = viewModel::dismissUpdateDialog,
                    title = { Text(strings.updateAvailableTitle(state.release.tagName)) },
                    text = { Text(strings.updatePermissionNote) },
                    confirmButton = {
                        Button(onClick = viewModel::installDownloadedApk) {
                            Text(strings.updateReadyToInstallButton)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = viewModel::dismissUpdateDialog) {
                            Text(strings.updateLaterButton)
                        }
                    }
                )
            }
            else -> Unit
        }
    }
}
