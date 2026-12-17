package com.xter.fcmxter

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import com.xter.fcmxter.ui.FcmZeroViewModel
import com.xter.fcmxter.ui.MainTab
import com.xter.fcmxter.ui.components.LanguagePickerDialog
import com.xter.fcmxter.ui.components.LiquidGlassBottomBar
import com.xter.fcmxter.ui.components.LiquidGlassTopBar
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.components.MilletDiagnosticBottomSheet
import com.xter.fcmxter.ui.components.OtaUpdateModalDialog
import com.xter.fcmxter.ui.getAppStrings
import com.xter.fcmxter.ui.resolveLanguage
import com.xter.fcmxter.ui.screens.DeviceScreen
import com.xter.fcmxter.ui.screens.DonateScreen
import com.xter.fcmxter.ui.screens.HomeScreen
import com.xter.fcmxter.ui.screens.SetEditScreen
import com.xter.fcmxter.ui.theme.FCMZeroTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val viewModel: FcmZeroViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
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
    val mtalkWakeResult by viewModel.mtalkWakeResult.collectAsStateWithLifecycle()
    val reconnectStatus by viewModel.reconnectStatus.collectAsStateWithLifecycle()
    val otaUpdateState by viewModel.otaUpdateState.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val isVietnamRegion by viewModel.isVietnamRegion.collectAsStateWithLifecycle()
    val diagnosticAdbCommand by viewModel.showDiagnosticSheet.collectAsStateWithLifecycle()

    val currentLang = remember(prefs.appLanguage) { resolveLanguage(prefs.appLanguage) }
    val strings = remember(currentLang) { getAppStrings(currentLang) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    var showLanguagePicker by remember { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.wakeFcmAndProbe(withVpnPulse = (result.resultCode == Activity.RESULT_OK))
    }

    val triggerFcmReconnect: () -> Unit = {
        if (com.xter.fcmxter.system.SystemProtectionHelper.isExternalVpnActive(context)) {
            viewModel.wakeFcmAndProbe(withVpnPulse = false)
        } else {
            val prepareIntent = FcmNetworkPulseVpnService.prepareIntent(context)
            if (prepareIntent != null) {
                vpnPermissionLauncher.launch(prepareIntent)
            } else {
                viewModel.wakeFcmAndProbe(withVpnPulse = true)
            }
        }
    }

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
        viewModel.maybeTriggerFirstLaunchNonXiaomiWriteSettings()
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentTab != MainTab.Home) {
        viewModel.selectTab(MainTab.Home)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowInsetsControllerCompat(window, view)
                controller.isAppearanceLightStatusBars = !prefs.isDarkTheme
                controller.isAppearanceLightNavigationBars = !prefs.isDarkTheme
            }
        }
    }

    FCMZeroTheme(darkTheme = prefs.isDarkTheme) {
        LiquidMeshBackground {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(bottom = 84.dp)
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

                        val saveableStateHolder = rememberSaveableStateHolder()
                        Crossfade(
                            targetState = currentTab,
                            modifier = Modifier.weight(1f),
                            label = "main_tab_crossfade"
                        ) { tab ->
                            key(tab) {
                                saveableStateHolder.SaveableStateProvider(tab.name) {
                                    when (tab) {
                                        MainTab.Home -> HomeScreen(
                                    strings = strings,
                                    homeState = homeState,
                                    snapshot = snapshot,
                                    mtalkWakeResult = mtalkWakeResult,
                                    reconnectStatus = reconnectStatus,
                                    selectedPackages = prefs.selectedPackages,
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onToggleShowSystemApps = viewModel::toggleShowSystemApps,
                                    onTogglePackage = viewModel::togglePackage,
                                    onWakeFcmNow = triggerFcmReconnect,
                                    onLaunchFcmDiagnostics = viewModel::launchFcmDiagnostics,
                                    onOpenGmsBatterySettings = viewModel::openGmsBatterySettings,
                                    onOpenOemAutostart = viewModel::openOemAutostartSettings,
                                    onOpenOemBackgroundPower = viewModel::openOemBackgroundPowerSettings,
                                    onProtectNow = viewModel::enforceProtectionNow,
                                    onCopyWhitelist = viewModel::copyMilletWhitelistToClipboard,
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
                                    mtalkWakeResult = mtalkWakeResult,
                                    reconnectStatus = reconnectStatus,
                                    otaUpdateState = otaUpdateState,
                                    onProtectNow = viewModel::enforceProtectionNow,
                                    onOpenFullPermissions = viewModel::openFullPermissionsSheet,
                                    onOpenMiuiAutostart = viewModel::openOemAutostartSettings,
                                    onOpenOemBackgroundPower = viewModel::openOemBackgroundPowerSettings,
                                    onToggleAutoProtection = viewModel::toggleAutoProtection,
                                    onTogglePersistentNotification = viewModel::togglePersistentNotification,
                                    onWakeFcmNow = triggerFcmReconnect,
                                    onOpenFcmDiagnostics = viewModel::launchFcmDiagnostics,
                                    onOpenGmsBatterySettings = viewModel::openGmsBatterySettings,
                                    onCopyWhitelist = viewModel::copyMilletWhitelistToClipboard,
                                    onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                                    onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                    onInstallDownloadedApk = {
                                        viewModel.installDownloadedApk {
                                            (context as? Activity)?.finishAffinity()
                                        }
                                    }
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
        OtaUpdateModalDialog(
            strings = strings,
            otaUpdateState = otaUpdateState,
            onDownload = viewModel::downloadAndInstallUpdate,
            onInstallNow = {
                viewModel.installDownloadedApk {
                    (context as? Activity)?.finishAffinity()
                }
            },
            onRetryCheck = { viewModel.checkForUpdates(isManual = true) },
            onDismiss = viewModel::dismissUpdateDialog
        )
    }

    diagnosticAdbCommand?.let { adbCmd ->
        MilletDiagnosticBottomSheet(
            strings = strings,
            adbCommand = adbCmd,
            onRunViaShizuku = viewModel::runMilletViaShizuku,
            onOpenShizukuApp = viewModel::openShizukuApp,
            onCopyAdbCommand = viewModel::copyAdbCommandToClipboard,
            onDismiss = viewModel::dismissDiagnosticSheet
        )
    }
}
