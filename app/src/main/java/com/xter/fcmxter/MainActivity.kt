package com.xter.fcmxter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.core.content.ContextCompat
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.CloudConfigParser
import com.xter.fcmxter.cloud.DeviceSpecsCollector
import com.xter.fcmxter.cloud.FirebaseCloudRepository
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import com.xter.fcmxter.service.LiveSubtitleService
import com.xter.fcmxter.service.ScreenTranslateService
import com.xter.fcmxter.ui.FcmZeroViewModel
import com.xter.fcmxter.ui.MainTab
import com.xter.fcmxter.ui.ScreenCapturePermissionActivity
import com.xter.fcmxter.ui.components.ForceUpdateDialog
import com.xter.fcmxter.ui.components.LanguagePickerDialog
import com.xter.fcmxter.ui.components.LiquidGlassBottomBar
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidGlassTopBar
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.components.MilletDiagnosticBottomSheet
import com.xter.fcmxter.ui.components.NotificationCenterSheet
import com.xter.fcmxter.ui.components.OtaUpdateModalDialog
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import com.xter.fcmxter.ui.AppLanguage
import com.xter.fcmxter.ui.getAppStrings
import com.xter.fcmxter.ui.resolveLanguage
import com.xter.fcmxter.ui.screens.AccessBlockedScreen
import com.xter.fcmxter.ui.screens.AdminChatScreen
import com.xter.fcmxter.ui.screens.AuthScreen
import com.xter.fcmxter.ui.screens.CameraTranslateScreen
import com.xter.fcmxter.ui.screens.ConversationTranslateScreen
import com.xter.fcmxter.ui.screens.DeviceScreen
import com.xter.fcmxter.ui.screens.HomeScreen
import com.xter.fcmxter.ui.screens.ProfileScreen
import com.xter.fcmxter.ui.screens.SetEditScreen
import com.xter.fcmxter.ui.screens.ToolScreen
import com.xter.fcmxter.ui.screens.weather.WeatherHubScreen
import com.xter.fcmxter.ui.screens.weather.WeatherHubTab
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.notification.LocalAlertNotifier
import com.xter.fcmxter.ui.theme.FCMZeroTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_TOOL_TAB = "extra_open_tool_tab"
        const val EXTRA_OPEN_CAMERA_TRANSLATE = "extra_open_camera_translate"
        const val EXTRA_OPEN_CONVERSATION_TRANSLATE = "extra_open_conversation_translate"
        const val EXTRA_TARGET_MENU = "extra_target_menu"
        const val MENU_WEATHER = "weather"
        const val EXTRA_WEATHER_TAB = "extra_weather_tab"
        const val WEATHER_TAB_GENERAL = "general"
        const val WEATHER_TAB_CALENDAR = "calendar"
    }

    private val viewModel: FcmZeroViewModel by viewModels()
    private val pendingNotificationAction = MutableStateFlow<String?>(null)
    private val pendingToolIntent = MutableStateFlow<String?>(null)
    private val pendingWeatherTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseCloudRepository.ensureFirebaseInitialized(applicationContext)
        LocalAlertNotifier.ensureChannel(applicationContext)
        captureNotificationAction(intent)
        captureToolIntent(intent)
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
            FcmZeroApp(
                viewModel = viewModel,
                pendingNotificationActionFlow = pendingNotificationAction.asStateFlow(),
                onNotificationActionConsumed = { pendingNotificationAction.value = null },
                pendingToolIntentFlow = pendingToolIntent.asStateFlow(),
                onToolIntentConsumed = { pendingToolIntent.value = null },
                pendingWeatherTabFlow = pendingWeatherTab.asStateFlow(),
                onWeatherTabConsumed = { pendingWeatherTab.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureNotificationAction(intent)
        captureToolIntent(intent)
    }

    private fun captureNotificationAction(intent: Intent?) {
        val action = intent?.getStringExtra(LocalAlertNotifier.EXTRA_NOTIFICATION_ACTION)
        if (!action.isNullOrBlank()) {
            pendingNotificationAction.value = action
            intent.removeExtra(LocalAlertNotifier.EXTRA_NOTIFICATION_ACTION)
        }
    }

    private fun captureToolIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getStringExtra(EXTRA_TARGET_MENU) == MENU_WEATHER) {
            pendingWeatherTab.value = intent.getStringExtra(EXTRA_WEATHER_TAB) ?: WEATHER_TAB_GENERAL
            intent.removeExtra(EXTRA_TARGET_MENU)
            intent.removeExtra(EXTRA_WEATHER_TAB)
            return
        }
        when {
            intent.getBooleanExtra(EXTRA_OPEN_CAMERA_TRANSLATE, false) -> {
                pendingToolIntent.value = EXTRA_OPEN_CAMERA_TRANSLATE
                intent.removeExtra(EXTRA_OPEN_CAMERA_TRANSLATE)
            }
            intent.getBooleanExtra(EXTRA_OPEN_CONVERSATION_TRANSLATE, false) -> {
                pendingToolIntent.value = EXTRA_OPEN_CONVERSATION_TRANSLATE
                intent.removeExtra(EXTRA_OPEN_CONVERSATION_TRANSLATE)
            }
            intent.getBooleanExtra(EXTRA_OPEN_TOOL_TAB, false) -> {
                pendingToolIntent.value = EXTRA_OPEN_TOOL_TAB
                intent.removeExtra(EXTRA_OPEN_TOOL_TAB)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.onAppResumed()
    }
}

@Composable
fun FcmZeroApp(
    viewModel: FcmZeroViewModel,
    pendingNotificationActionFlow: StateFlow<String?> = MutableStateFlow(null),
    onNotificationActionConsumed: () -> Unit = {},
    pendingToolIntentFlow: StateFlow<String?> = MutableStateFlow(null),
    onToolIntentConsumed: () -> Unit = {},
    pendingWeatherTabFlow: StateFlow<String?> = MutableStateFlow(null),
    onWeatherTabConsumed: () -> Unit = {}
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
    val cloudGate by viewModel.cloudGateState.collectAsStateWithLifecycle()
    val hardwareSpecs by viewModel.hardwareSpecs.collectAsStateWithLifecycle()
    val toolState by viewModel.toolState.collectAsStateWithLifecycle()

    val currentLang = remember(prefs.appLanguage) { resolveLanguage(prefs.appLanguage) }
    val strings = remember(currentLang) { getAppStrings(currentLang) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    var showLanguagePicker by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var notificationsInitialTab by remember { mutableIntStateOf(0) }
    var showCameraTranslate by remember { mutableStateOf(false) }
    var showConversationTranslate by remember { mutableStateOf(false) }
    var showAdminChat by remember { mutableStateOf(false) }
    var showSetEditSubScreen by remember { mutableStateOf(false) }
    var weatherActiveTab by remember { mutableStateOf(WeatherHubTab.WIDGET) }
    var locationRequestedThisSession by remember { mutableStateOf(false) }
    var notificationPermissionRequestedThisSession by remember { mutableStateOf(false) }
    val pendingNotificationAction by pendingNotificationActionFlow.collectAsStateWithLifecycle()
    val pendingToolIntent by pendingToolIntentFlow.collectAsStateWithLifecycle()
    val pendingWeatherTab by pendingWeatherTabFlow.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        PreferencesRepository.setRequestedPostNotificationsSync(context, true)
    }

    val maybeRequestPostNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !notificationPermissionRequestedThisSession &&
            !PreferencesRepository.hasRequestedPostNotificationsSync(context) &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionRequestedThisSession = true
            PreferencesRepository.setRequestedPostNotificationsSync(context, true)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshLocationAndHardwareSpecs()
        maybeRequestPostNotifications()
    }

    @Suppress("DEPRECATION")
    val legacySignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        coroutineScope.launch {
            Log.i(
                FirebaseCloudRepository.TAG_AUTH,
                "[LegacyGoogleSignInResult] resultCode=${result.resultCode}, hasData=${result.data != null}"
            )
            val intentData = result.data
            if (intentData == null) {
                val fallbackCode = if (result.resultCode == Activity.RESULT_CANCELED) {
                    12501
                } else {
                    CommonStatusCodes.ERROR
                }
                val errMsg = FirebaseCloudRepository.formatGoogleSignInError(
                    statusCode = fallbackCode,
                    exceptionClass = "ActivityResult",
                    rawMessage = "resultCode=${result.resultCode} (no Intent data returned)"
                )
                Log.w(FirebaseCloudRepository.TAG_AUTH, "[LegacyGoogleSignInEmpty] $errMsg")
                viewModel.setAuthError(errMsg)
                return@launch
            }

            val task = GoogleSignIn.getSignedInAccountFromIntent(intentData)
            val idToken = try {
                task.getResult(ApiException::class.java)?.idToken
            } catch (e: CancellationException) {
                viewModel.setAuthLoading(false)
                throw e
            } catch (e: ApiException) {
                FirebaseCloudRepository.logAuthError("LegacyGoogleSignInApiException", e, e.statusCode)
                viewModel.setAuthError(
                    FirebaseCloudRepository.formatGoogleSignInError(
                        statusCode = e.statusCode,
                        exceptionClass = e.javaClass.simpleName,
                        rawMessage = e.localizedMessage ?: e.status.statusMessage
                    )
                )
                return@launch
            } catch (e: Exception) {
                FirebaseCloudRepository.logAuthError("LegacyGoogleSignIn", e)
                viewModel.setAuthError(
                    FirebaseCloudRepository.formatGoogleSignInError(
                        exceptionClass = e.javaClass.simpleName,
                        rawMessage = e.localizedMessage ?: e.message
                    )
                )
                return@launch
            }

            if (idToken.isNullOrBlank()) {
                val msg = FirebaseCloudRepository.formatGoogleSignInError(
                    statusCode = CommonStatusCodes.DEVELOPER_ERROR,
                    exceptionClass = "MissingIdToken",
                    rawMessage = "Google Play Services returned null/empty idToken (resultCode=${result.resultCode})"
                )
                Log.e(FirebaseCloudRepository.TAG_AUTH, "[LegacyGoogleSignInNoToken] $msg")
                viewModel.setAuthError(msg)
                return@launch
            }

            FirebaseCloudRepository.signInFirebaseWithGoogleIdToken(idToken, context)
                .onSuccess { viewModel.onGoogleAuthCompleted() }
                .onFailure { err ->
                    FirebaseCloudRepository.logAuthError("FirebaseSignInWithCredential", err)
                    viewModel.setAuthError(
                        FirebaseCloudRepository.formatGoogleSignInError(
                            exceptionClass = err.javaClass.simpleName,
                            rawMessage = err.localizedMessage ?: err.message
                        )
                    )
                }
        }
    }

    val launchInteractiveGoogleSignIn: () -> Unit = launch@{
        if (!viewModel.tryBeginInteractiveSignIn()) return@launch
        coroutineScope.launch {
            try {
                when (val outcome = FirebaseCloudRepository.signInInteractiveWithCredentialManager(context)) {
                    is FirebaseCloudRepository.CredentialSignInOutcome.Success -> {
                        viewModel.onGoogleAuthCompleted()
                    }
                    is FirebaseCloudRepository.CredentialSignInOutcome.NeedsLegacyFallback -> {
                        val client = FirebaseCloudRepository.buildLegacyGoogleSignInClient(context)
                        Log.i(
                            FirebaseCloudRepository.TAG_AUTH,
                            "[LegacyGoogleSignIn] Launching one-shot GoogleSignInClient fallback"
                        )
                        runCatching {
                            legacySignInLauncher.launch(client.signInIntent)
                        }.onFailure { err ->
                            FirebaseCloudRepository.logAuthError("LegacyLauncher", err)
                            viewModel.setAuthError(
                                FirebaseCloudRepository.formatGoogleSignInError(
                                    exceptionClass = err.javaClass.simpleName,
                                    rawMessage = err.localizedMessage ?: outcome.cause.localizedMessage
                                )
                            )
                        }
                    }
                    is FirebaseCloudRepository.CredentialSignInOutcome.Error -> {
                        viewModel.setAuthError(outcome.message)
                    }
                }
            } catch (e: CancellationException) {
                viewModel.setAuthLoading(false)
                throw e
            } catch (e: Exception) {
                FirebaseCloudRepository.logAuthError("InteractiveSignInUnexpected", e)
                viewModel.setAuthError(
                    FirebaseCloudRepository.formatGoogleSignInError(
                        exceptionClass = e.javaClass.simpleName,
                        rawMessage = e.localizedMessage ?: e.message
                    )
                )
            }
        }
    }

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
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(cloudGate.isSignedIn, cloudGate.accessResult.gateStatus) {
        if (cloudGate.isSignedIn && cloudGate.accessResult.gateStatus == AccessGateStatus.APPROVED) {
            viewModel.maybeTriggerFirstLaunchNonXiaomiWriteSettings()
        }
    }

    val isMainAppUnlocked = cloudGate.isSignedIn &&
        cloudGate.accessResult.gateStatus == AccessGateStatus.APPROVED

    LaunchedEffect(isMainAppUnlocked, locationRequestedThisSession) {
        if (isMainAppUnlocked && !locationRequestedThisSession) {
            locationRequestedThisSession = true
            if (!DeviceSpecsCollector.hasLocationPermission(context)) {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                viewModel.refreshLocationAndHardwareSpecs()
                maybeRequestPostNotifications()
            }
        }
    }

    LaunchedEffect(pendingNotificationAction, isMainAppUnlocked) {
        val action = pendingNotificationAction ?: return@LaunchedEffect
        if (!isMainAppUnlocked) return@LaunchedEffect
        when (action) {
            LocalAlertNotifier.ACTION_OPEN_UPDATE -> {
                viewModel.openUpdatePromptFromNotification()
            }
            LocalAlertNotifier.ACTION_OPEN_ANNOUNCEMENTS -> {
                notificationsInitialTab = 0
                showNotificationsSheet = true
            }
            LocalAlertNotifier.ACTION_OPEN_INBOX -> {
                notificationsInitialTab = 1
                showNotificationsSheet = true
            }
        }
        onNotificationActionConsumed()
    }

    LaunchedEffect(pendingToolIntent, isMainAppUnlocked) {
        val toolAction = pendingToolIntent ?: return@LaunchedEffect
        if (!isMainAppUnlocked) return@LaunchedEffect
        viewModel.selectTab(MainTab.Tool)
        when (toolAction) {
            MainActivity.EXTRA_OPEN_CAMERA_TRANSLATE -> showCameraTranslate = true
            MainActivity.EXTRA_OPEN_CONVERSATION_TRANSLATE -> showConversationTranslate = true
        }
        onToolIntentConsumed()
    }

    LaunchedEffect(pendingWeatherTab, isMainAppUnlocked) {
        val tabId = pendingWeatherTab ?: return@LaunchedEffect
        if (!isMainAppUnlocked) return@LaunchedEffect
        weatherActiveTab = WeatherHubTab.fromId(tabId)
        showSetEditSubScreen = false
        viewModel.setSetEditActive(false)
        viewModel.selectTab(MainTab.Weather)
        onWeatherTabConsumed()
    }

    LaunchedEffect(isMainAppUnlocked) {
        if (!isMainAppUnlocked) {
            showCameraTranslate = false
            showConversationTranslate = false
            showAdminChat = false
            showSetEditSubScreen = false
            viewModel.setSetEditActive(false)
            showNotificationsSheet = false
        }
    }

    BackHandler(
        enabled = isMainAppUnlocked &&
            currentTab != MainTab.Home &&
            !showNotificationsSheet &&
            !showCameraTranslate &&
            !showConversationTranslate &&
            !showAdminChat &&
            !showSetEditSubScreen
    ) {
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
            when {
                !cloudGate.isSignedIn -> {
                    AuthScreen(
                        strings = strings,
                        appLanguage = currentLang,
                        isDarkTheme = prefs.isDarkTheme,
                        deviceId = hardwareSpecs.deviceId,
                        isLoading = cloudGate.isAuthChecking,
                        errorMessage = cloudGate.authError,
                        onToggleLanguage = { showLanguagePicker = true },
                        onToggleTheme = viewModel::toggleTheme,
                        onSignInClick = launchInteractiveGoogleSignIn
                    )
                }

                cloudGate.accessResult.gateStatus != AccessGateStatus.APPROVED -> {
                    AccessBlockedScreen(
                        strings = strings,
                        accessResult = cloudGate.accessResult,
                        deviceId = hardwareSpecs.deviceId,
                        deviceRegionModel = hardwareSpecs.deviceRegionModel,
                        userEmail = cloudGate.userProfile?.email.orEmpty(),
                        isChecking = cloudGate.isCheckingAccess,
                        deviceMessages = cloudGate.deviceMessages,
                        isSendingMessage = cloudGate.isSendingInboxMessage,
                        onSendMessage = viewModel::sendDeviceMessage,
                        onRecheckStatus = viewModel::refreshCloudGateAndSync,
                        onSignOut = { viewModel.signOutCloud(context) }
                    )
                }

                else -> {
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
                                    onToggleTheme = viewModel::toggleTheme,
                                    unreadNotificationsCount = cloudGate.totalUnreadCount,
                                    onOpenNotifications = {
                                        notificationsInitialTab = 0
                                        showNotificationsSheet = true
                                    }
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
                                                    deviceRegionModel = hardwareSpecs.deviceRegionModel,
                                                    romProfile = snapshot.romProfile
                                                )
                                                MainTab.Weather -> WeatherHubScreen(
                                                    initialTab = weatherActiveTab,
                                                    isEmbeddedTab = true,
                                                    onTabSelected = { weatherActiveTab = it }
                                                )
                                                MainTab.Tool -> ToolScreen(
                                                    uiState = toolState,
                                                    isVietnamese = currentLang == AppLanguage.VI,
                                                    onToggleFloatingBar = viewModel::toggleFloatingTranslate,
                                                    onStartLiveSubtitle = {
                                                        if (LiveSubtitleService.isRunning) {
                                                            LiveSubtitleService.stop(context)
                                                            viewModel.refreshToolState()
                                                        } else {
                                                            context.startActivity(
                                                                ScreenCapturePermissionActivity.createIntent(
                                                                    context,
                                                                    ScreenCapturePermissionActivity.MODE_LIVE_SUBTITLE
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onStartScreenTranslate = {
                                                        if (ScreenTranslateService.isRunning) {
                                                            ScreenTranslateService.stop(context)
                                                            viewModel.refreshToolState()
                                                        } else {
                                                            context.startActivity(
                                                                ScreenCapturePermissionActivity.createIntent(
                                                                    context,
                                                                    ScreenCapturePermissionActivity.MODE_SCREEN_TRANSLATE
                                                                )
                                                            )
                                                        }
                                                    },
                                                    onOpenCameraTranslate = { showCameraTranslate = true },
                                                    onOpenConversationTranslate = { showConversationTranslate = true },
                                                    onSelectTargetLang = viewModel::selectTranslateTargetLang,
                                                    onDownloadModels = viewModel::downloadTranslateModels,
                                                    onSubtitleFontSizeChange = viewModel::setSubtitleFontSize,
                                                    onSubtitleOpacityChange = viewModel::setSubtitleOpacity,
                                                    onPinTranslateTile = viewModel::requestAddTranslateTile,
                                                    onOpenOverlaySettings = viewModel::openOverlayPermissionSettings,
                                                    onOpenVoiceInputSettings = viewModel::openVoiceInputSettings,
                                                    onCheckGeminiContext = viewModel::checkGeminiContextHealth
                                                )
                                                MainTab.Device -> DeviceScreen(
                                                    strings = strings,
                                                    homeState = homeState,
                                                    snapshot = snapshot,
                                                    mtalkWakeResult = mtalkWakeResult,
                                                    reconnectStatus = reconnectStatus,
                                                    onProtectNow = viewModel::enforceProtectionNow,
                                                    onOpenFullPermissions = viewModel::openFullPermissionsSheet,
                                                    onOpenMiuiAutostart = viewModel::openOemAutostartSettings,
                                                    onOpenOemBackgroundPower = viewModel::openOemBackgroundPowerSettings,
                                                    onToggleAutoProtection = viewModel::toggleAutoProtection,
                                                    onTogglePersistentNotification = viewModel::togglePersistentNotification,
                                                    onWakeFcmNow = triggerFcmReconnect,
                                                    onLaunchFcmDiagnostics = viewModel::launchFcmDiagnostics,
                                                    onOpenGmsBatterySettings = viewModel::openGmsBatterySettings,
                                                    onCopyWhitelist = viewModel::copyMilletWhitelistToClipboard,
                                                    onRequestWriteSettings = viewModel::openManageWriteSettings,
                                                    onRequestIgnoreBattery = viewModel::requestIgnoreBatteryOptimizations,
                                                    onOpenSetEdit = {
                                                        showSetEditSubScreen = true
                                                        viewModel.setSetEditActive(true)
                                                    }
                                                )
                                                MainTab.Profile -> ProfileScreen(
                                                    strings = strings,
                                                    userProfile = cloudGate.userProfile,
                                                    hardwareSpecs = hardwareSpecs,
                                                    romProfile = snapshot.romProfile,
                                                    accessResult = cloudGate.accessResult,
                                                    otaUpdateState = otaUpdateState,
                                                    isCloudOffline = cloudGate.isCloudOffline,
                                                    unreadNotificationsCount = cloudGate.totalUnreadCount,
                                                    onOpenInbox = {
                                                        notificationsInitialTab = 1
                                                        showNotificationsSheet = true
                                                    },
                                                    onOpenAdminChat = {
                                                        showAdminChat = true
                                                    },
                                                    onSignOut = { viewModel.signOutCloud(context) },
                                                    onSaveQrToGallery = viewModel::saveDonateQrToGallery,
                                                    onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                                                    onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                                    onInstallDownloadedApk = {
                                                        viewModel.installDownloadedApk {
                                                            (context as? Activity)?.finishAffinity()
                                                        }
                                                    },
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
            if (isMainAppUnlocked && showSetEditSubScreen) {
                BackHandler {
                    showSetEditSubScreen = false
                    viewModel.setSetEditActive(false)
                }
                LiquidMeshBackground {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassCircleBackButton(
                                onClick = {
                                    showSetEditSubScreen = false
                                    viewModel.setSetEditActive(false)
                                },
                                contentDescription = "Quay lại Thiết bị"
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = strings.tabSetEdit,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        SetEditScreen(
                            strings = strings,
                            uiState = setEditState,
                            homeState = homeState,
                            snapshot = snapshot,
                            selectedPackages = prefs.selectedPackages,
                            onSearchAppsChange = viewModel::updateSearchQuery,
                            onToggleShowSystemApps = viewModel::toggleShowSystemApps,
                            onTogglePackage = viewModel::togglePackage,
                            onOpenAppDetails = viewModel::openAppDetails,
                            onSelectTable = viewModel::selectSetEditTable,
                            onSearchQueryChange = viewModel::updateSetEditSearch,
                            onOpenEditDialog = viewModel::openEditSettingDialog,
                            onCloseEditDialog = viewModel::closeEditSettingDialog,
                            onOpenAddDialog = viewModel::openAddSettingDialog,
                            onCloseAddDialog = viewModel::closeAddSettingDialog,
                            onSaveSetting = viewModel::saveSetting,
                            onDeleteSetting = viewModel::deleteSetting,
                            onRefresh = viewModel::loadSettingsForCurrentTable,
                            onRequestWriteSettings = viewModel::openManageWriteSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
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

    val forceCfg = cloudGate.forceUpdateConfig
    val isForceUpdateRequired = forceCfg != null &&
        CloudConfigParser.shouldForceUpdate(forceCfg, BuildConfig.VERSION_CODE.toLong())

    if (isForceUpdateRequired) {
        ForceUpdateDialog(
            strings = strings,
            config = forceCfg!!,
            otaUpdateState = otaUpdateState,
            onUpdateNowClick = viewModel::startForceUpdateDownload,
            onInstallDownloadedApk = {
                viewModel.installDownloadedApk {
                    (context as? Activity)?.finishAffinity()
                }
            }
        )
    } else if (showUpdateDialog && isMainAppUnlocked) {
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

    if (isMainAppUnlocked) {
        if (showNotificationsSheet) {
            NotificationCenterSheet(
                strings = strings,
                announcements = cloudGate.announcements,
                deviceMessages = cloudGate.deviceMessages,
                unreadAnnouncementsCount = cloudGate.unreadAnnouncementsCount,
                unreadDeviceMessagesCount = cloudGate.unreadDeviceMessagesCount,
                isSendingMessage = cloudGate.isSendingInboxMessage,
                isDarkTheme = prefs.isDarkTheme,
                initialTabIndex = notificationsInitialTab,
                onMarkAnnouncementsRead = viewModel::markAnnouncementsRead,
                onMarkDeviceMessagesRead = viewModel::markDeviceMessagesRead,
                onSendDeviceMessage = viewModel::sendDeviceMessage,
                onVisibleTabChanged = viewModel::setNotificationsSheetVisibility,
                onDismiss = { showNotificationsSheet = false }
            )
        }
        if (showAdminChat) {
            AdminChatScreen(
                strings = strings,
                deviceMessages = cloudGate.deviceMessages,
                isSendingMessage = cloudGate.isSendingInboxMessage,
                isDarkTheme = prefs.isDarkTheme,
                onMarkDeviceMessagesRead = viewModel::markDeviceMessagesRead,
                onSendDeviceMessage = viewModel::sendDeviceMessage,
                onBack = { showAdminChat = false }
            )
        }
        if (showCameraTranslate) {
            CameraTranslateScreen(
                targetLangCode = toolState.targetLangCode,
                isVietnamese = currentLang == AppLanguage.VI,
                onBack = { showCameraTranslate = false }
            )
        }
        if (showConversationTranslate) {
            ConversationTranslateScreen(
                defaultTargetLang = toolState.targetLangCode,
                isVietnamese = currentLang == AppLanguage.VI,
                onBack = { showConversationTranslate = false }
            )
        }
        diagnosticAdbCommand?.let { adbCmd ->
            MilletDiagnosticBottomSheet(
                strings = strings,
                adbCommand = adbCmd,
                onCopyAdbCommand = viewModel::copyAdbCommandToClipboard,
                onDismiss = viewModel::dismissDiagnosticSheet
            )
        }
    }
}
