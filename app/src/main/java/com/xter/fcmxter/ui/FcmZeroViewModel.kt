package com.xter.fcmxter.ui

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.atomic.AtomicBoolean
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.cloud.AccessControlResult
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.CloudConfigParser
import com.xter.fcmxter.cloud.CloudGateUiState
import com.xter.fcmxter.cloud.DeviceHardwareSpecs
import com.xter.fcmxter.cloud.DeviceSpecsCollector
import com.xter.fcmxter.cloud.FirebaseCloudRepository
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.data.UserPreferences
import com.xter.fcmxter.notification.LocalAlertNotifier
import com.xter.fcmxter.service.AppHideWatchService
import com.xter.fcmxter.service.AssistantRebindJobService
import com.xter.fcmxter.service.CircleToSearchTileService
import com.xter.fcmxter.service.FcmGuardJobService
import com.xter.fcmxter.service.FcmGuardService
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import com.xter.fcmxter.service.GeminiEventLogService
import com.xter.fcmxter.service.GeminiOverlayBarService
import com.xter.fcmxter.service.GeminiShortcutTileService
import com.xter.fcmxter.service.KeepAliveTileService
import com.xter.fcmxter.service.WatchdogJobService
import com.xter.fcmxter.setedit.SetEditRepository
import com.xter.fcmxter.setedit.SetEditSettingsHelper
import com.xter.fcmxter.setedit.SettingItem
import com.xter.fcmxter.setedit.SettingTable
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import com.xter.fcmxter.system.ChineseRomEngine
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.FcmReconnectLiveStatus
import com.xter.fcmxter.system.FcmWakeResult
import com.xter.fcmxter.system.GeminiAssistantController
import com.xter.fcmxter.system.GmsDiagnosticStatus
import com.xter.fcmxter.system.InstalledAppInfo
import com.xter.fcmxter.system.ReconnectPipelineStage
import com.xter.fcmxter.system.ShizukuShellHelper
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.system.UsbDebugShieldManager
import com.xter.fcmxter.system.VietnamRegionDetector
import com.xter.fcmxter.ui.components.UsbDebugShieldUiState
import com.xter.fcmxter.ui.screens.GeminiHubUiState
import com.xter.fcmxter.update.GitHubReleaseInfo
import com.xter.fcmxter.update.GitHubUpdateManager
import com.xter.fcmxter.update.OtaUpdateState
import com.xter.fcmxter.worker.ProtectionSyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class MainTab {
    Home, SetEdit, Gemini, Device, Profile
}

data class HomeUiState(
    val apps: List<InstalledAppInfo> = emptyList(),
    val isLoadingApps: Boolean = true,
    val searchQuery: String = "",
    val showSystemApps: Boolean = false,
    val gmsStatus: GmsDiagnosticStatus = GmsDiagnosticStatus(
        gmsInstalled = true,
        gsfInstalled = true,
        locationProviderReady = true,
        findMyDeviceReady = true,
        gmsWhitelistedInMillet = true,
        totalWhitelistedCount = 0
    )
)

data class SetEditUiState(
    val selectedTable: SettingTable = SettingTable.SYSTEM,
    val settingsList: List<SettingItem> = emptyList(),
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val editingItem: SettingItem? = null,
    val isAddDialogOpen: Boolean = false,
    val writeSettingsGranted: Boolean = false,
    val writeSecureGranted: Boolean = false
)

class FcmZeroViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)

    private val _isVietnamRegion = MutableStateFlow(VietnamRegionDetector.detectFastSync(application))
    val isVietnamRegion: StateFlow<Boolean> = _isVietnamRegion.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private fun currentStrings(): AppStrings = getAppStrings(resolveLanguage(preferences.value.appLanguage))

    private val _currentTab = MutableStateFlow(MainTab.Home)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _homeState = MutableStateFlow(HomeUiState())
    val homeState: StateFlow<HomeUiState> = _homeState.asStateFlow()

    private val _setEditState = MutableStateFlow(SetEditUiState())
    val setEditState: StateFlow<SetEditUiState> = _setEditState.asStateFlow()

    private val _protectionSnapshot = MutableStateFlow(
        DeviceProtectionSnapshot(
            fcmZeroWhitelisted = false,
            milletContainsApp = false,
            fcmZeroAutostartGranted = false,
            autostartCheckSupported = false,
            selfMaintenanceGranted = false,
            writeSettingsGranted = false,
            batteryOptimizationIgnored = false,
            automaticProtectionEnabled = false,
            requiredGmsItemsReady = false,
            persistentNotificationActive = FcmKeepAliveService.isRunning,
            rawMilletNoRestrict = ""
        )
    )
    val protectionSnapshot: StateFlow<DeviceProtectionSnapshot> = _protectionSnapshot.asStateFlow()

    private val _otaUpdateState = MutableStateFlow<OtaUpdateState>(OtaUpdateState.Idle)
    val otaUpdateState: StateFlow<OtaUpdateState> = _otaUpdateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _mtalkWakeResult = MutableStateFlow<FcmWakeResult?>(null)
    val mtalkWakeResult: StateFlow<FcmWakeResult?> = _mtalkWakeResult.asStateFlow()

    private val _reconnectStatus = MutableStateFlow(
        FcmReconnectLiveStatus(
            vpnPrepared = false,
            externalVpnActive = SystemProtectionHelper.isExternalVpnActive(application),
            shizukuRunning = SystemProtectionHelper.isShizukuRunning(),
            shizukuGranted = SystemProtectionHelper.isShizukuGranted()
        )
    )
    val reconnectStatus: StateFlow<FcmReconnectLiveStatus> = _reconnectStatus.asStateFlow()

    private val _usbDebugShieldState = MutableStateFlow(
        UsbDebugShieldUiState(
            enabled = PreferencesRepository.isUsbDebugShieldEnabledSync(application),
            forceDarkEnabled = PreferencesRepository.isForceDarkPerAppEnabledSync(application),
            forceDarkActive = PreferencesRepository.isForceDarkActiveSync(application),
            selectedPackages = PreferencesRepository.getUsbDebugShieldPackagesSync(application),
            usageStatsGranted = UsbDebugShieldManager.hasUsageStatsPermission(application),
            writeSecureGranted = UsbDebugShieldManager.hasWriteSecureSettings(application),
            shizukuGranted = SystemProtectionHelper.isShizukuGranted(),
            isCurrentlyShielded = PreferencesRepository.isUsbDebugCurrentlyShieldedSync(application)
        )
    )
    val usbDebugShieldState: StateFlow<UsbDebugShieldUiState> = _usbDebugShieldState.asStateFlow()

    private val _geminiHubState = MutableStateFlow(
        GeminiHubUiState(
            circleToSearchEnabled = PreferencesRepository.isCircleToSearchEnabledSync(application),
            cornerSwipeEnabled = PreferencesRepository.isCornerSwipeEnabledSync(application),
            cornerOverlayBarEnabled = PreferencesRepository.isCornerOverlayBarEnabledSync(application),
            cornerOverlayBarRunning = GeminiOverlayBarService.isRunning,
            assistantAutoRebindEnabled = PreferencesRepository.isAssistantAutoRebindEnabledSync(application),
            currentAssistantValue = "none",
            powerButtonOverrideEnabled = PreferencesRepository.isPowerButtonGeminiEnabledSync(application),
            eventLogServiceRunning = GeminiEventLogService.isRunning,
            shizukuRunning = ShizukuShellHelper.isShizukuRunning(),
            shizukuGranted = ShizukuShellHelper.isShizukuGranted(),
            writeSecureGranted = SystemProtectionHelper.hasWriteSecureSettings(application),
            readLogsGranted = ShizukuShellHelper.hasReadLogsPermission(application),
            overlayGranted = ShizukuShellHelper.hasOverlayPermission(application),
            usageStatsGranted = UsbDebugShieldManager.hasUsageStatsPermission(application)
        )
    )
    val geminiHubState: StateFlow<GeminiHubUiState> = _geminiHubState.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _showDiagnosticSheet = MutableStateFlow<String?>(null)
    val showDiagnosticSheet: StateFlow<String?> = _showDiagnosticSheet.asStateFlow()

    private val _hardwareSpecs = MutableStateFlow(
        DeviceHardwareSpecs(deviceId = DeviceSpecsCollector.getStableDeviceId(application))
    )
    val hardwareSpecs: StateFlow<DeviceHardwareSpecs> = _hardwareSpecs.asStateFlow()

    private val _cloudGateState = MutableStateFlow(
        run {
            FirebaseCloudRepository.ensureFirebaseInitialized(application)
            val persistedStatus = PreferencesRepository.persistedAccessGateStatus(application)
            CloudGateUiState(
                isSignedIn = FirebaseCloudRepository.currentUser(application) != null,
                userProfile = FirebaseCloudRepository.getCurrentProfile(application),
                accessResult = AccessControlResult(
                    gateStatus = persistedStatus,
                    reason = "",
                    checkedFromNetwork = false
                )
            )
        }
    )
    val cloudGateState: StateFlow<CloudGateUiState> = _cloudGateState.asStateFlow()

    private val signingInLock = AtomicBoolean(false)
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var milletObserver: ContentObserver? = null
    private var accessObserverJob: Job? = null
    private var remoteUpdateObserverJob: Job? = null
    private var announcementsObserverJob: Job? = null
    private var deviceMessagesObserverJob: Job? = null
    @Volatile
    private var isNotificationsSheetOpen: Boolean = false
    @Volatile
    private var activeNotificationsTab: Int = 0

    fun setNotificationsSheetVisibility(isOpen: Boolean, activeTab: Int) {
        isNotificationsSheetOpen = isOpen
        activeNotificationsTab = activeTab
    }

    private fun isVietnameseUi(): Boolean =
        resolveLanguage(preferences.value.appLanguage) == AppLanguage.VI

    init {
        GitHubUpdateManager.cleanOldApkUpdates(application)
        val isBlocked = PreferencesRepository.isAccessBlockedSync(application)
        if (isBlocked) {
            ProtectionFreezeManager.freezeAll(application)
        } else {
            ensureKeepAliveServiceSynced(application)
            autoMergeMilletIfPermitted()
            probeMtalkQuietly()
        }
        registerMilletContentObserver()
        refreshSnapshot()
        loadInstalledApps()
        loadSettingsForCurrentTable()
        checkForUpdates(isManual = false)
        registerFirebaseAuthListener()
        startRemoteUpdateObserver()
        refreshCloudGateAndSync()

        viewModelScope.launch {
            preferences.collect {
                refreshSnapshot()
            }
        }
    }

    private fun ensureKeepAliveServiceSynced(app: Application) {
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            ProtectionFreezeManager.freezeAll(app)
            return
        }
        val persisted = PreferencesRepository.isKeepAliveEnabledSync(app)
        val shieldEnabled = PreferencesRepository.isUsbDebugShieldEnabledSync(app) ||
            PreferencesRepository.isForceDarkPerAppEnabledSync(app)
        val guardNeeded = PreferencesRepository.isAnyBackgroundGuardNeededSync(app)
        if (persisted) {
            WatchdogJobService.schedule(app)
            if (!FcmKeepAliveService.isRunning) {
                FcmKeepAliveService.start(app)
            }
        }
        if (guardNeeded) {
            FcmGuardJobService.schedule(app)
            if (!FcmGuardService.isRunning) {
                FcmGuardService.start(app)
            }
        }
        if (shieldEnabled && !AppHideWatchService.isRunning) {
            AppHideWatchService.start(app)
        }
        if (PreferencesRepository.isCornerOverlayBarEnabledSync(app) &&
            ShizukuShellHelper.hasOverlayPermission(app) &&
            !GeminiOverlayBarService.isRunning
        ) {
            GeminiOverlayBarService.start(app)
        }
        if (PreferencesRepository.isPowerButtonGeminiEnabledSync(app) &&
            ShizukuShellHelper.hasReadLogsPermission(app) &&
            !GeminiEventLogService.isRunning
        ) {
            GeminiEventLogService.start(app)
        }
    }

    private fun probeMtalkQuietly() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        viewModelScope.launch {
            // Never auto-start FcmNetworkPulseVpnService or call VpnService.prepare() on launch;
            // only send passive FCM heartbeat broadcasts and probe mtalk safely.
            val initial = SystemProtectionHelper.wakeFcmAndProbeMtalk(app)
            _mtalkWakeResult.value = initial
            _reconnectStatus.update {
                it.copy(externalVpnActive = initial.externalVpnDetected)
            }
        }
    }

    override fun onCleared() {
        accessObserverJob?.cancel()
        accessObserverJob = null
        remoteUpdateObserverJob?.cancel()
        remoteUpdateObserverJob = null
        announcementsObserverJob?.cancel()
        announcementsObserverJob = null
        deviceMessagesObserverJob?.cancel()
        deviceMessagesObserverJob = null
        authStateListener?.let { listener ->
            runCatching { FirebaseCloudRepository.getAuthOrNull()?.removeAuthStateListener(listener) }
        }
        authStateListener = null
        milletObserver?.let {
            runCatching {
                getApplication<Application>().contentResolver.unregisterContentObserver(it)
            }
        }
        milletObserver = null
        super.onCleared()
    }

    private fun registerMilletContentObserver() {
        val app = getApplication<Application>()
        if (!ChineseRomEngine.detectRomProfile().usesMilletTable) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                if (SystemProtectionHelper.isWritingMillet) return
                if (PreferencesRepository.isAccessBlockedSync(app)) {
                    ProtectionFreezeManager.freezeAll(app)
                    return
                }
                viewModelScope.launch {
                    withContext(Dispatchers.IO) {
                        if (!PreferencesRepository.isAccessBlockedSync(app) &&
                            SystemProtectionHelper.canSelfMaintainWhitelist(app) &&
                            !SystemProtectionHelper.hasAllMandatoryCorePackages(app)
                        ) {
                            SystemProtectionHelper.writeMilletWhitelist(
                                app,
                                preferences.value.selectedPackages
                            )
                        }
                    }
                    refreshSnapshot()
                    if (currentTab.value == MainTab.SetEdit) {
                        loadSettingsForCurrentTable()
                    }
                }
            }
        }
        milletObserver = observer
        val uris = listOfNotNull(
            runCatching { Settings.System.getUriFor(SystemProtectionHelper.MILLET_KEY) }.getOrNull(),
            runCatching { Settings.System.getUriFor("system_locales") }.getOrNull()
        )
        uris.forEach { uri ->
            try {
                app.contentResolver.registerContentObserver(uri, false, observer)
            } catch (_: Throwable) {
            }
        }
    }

    private fun autoMergeMilletIfPermitted() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        if (!ChineseRomEngine.detectRomProfile().usesMilletTable) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                if (PreferencesRepository.isAccessBlockedSync(app)) return@withContext null
                if (SystemProtectionHelper.canSelfMaintainWhitelist(app) ||
                    SystemProtectionHelper.isLegacyWriteSettingsTarget(app)
                ) {
                    SetEditSettingsHelper.writeMilletWhitelist(
                        app,
                        preferences.value.selectedPackages
                    )
                } else {
                    null
                }
            }
            if (result != null) {
                refreshSnapshot()
            }
        }
    }

    fun maybeTriggerFirstLaunchNonXiaomiWriteSettings() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        if (SystemProtectionHelper.isXiaomiDevice()) return
        if (SystemProtectionHelper.hasWriteSettings(app)) return
        if (PreferencesRepository.hasShownNonXiaomiWritePromptSync(app)) return
        PreferencesRepository.setShownNonXiaomiWritePromptSync(app, true)
        SystemProtectionHelper.openManageWriteSettings(app)
    }

    fun onAppResumed() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            ProtectionFreezeManager.freezeAll(app)
        } else {
            ensureKeepAliveServiceSynced(app)
            autoMergeMilletIfPermitted()
        }
        refreshSnapshot()
        _isVietnamRegion.value = VietnamRegionDetector.detectFastSync(app)
        if (currentTab.value == MainTab.SetEdit) {
            loadSettingsForCurrentTable()
        }
        refreshCloudGateAndSync()
    }

    private fun registerFirebaseAuthListener() {
        val app = getApplication<Application>()
        val auth = FirebaseCloudRepository.getAuthOrNull(app) ?: return
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            val profile = FirebaseCloudRepository.getCurrentProfile(app)
            val prevSignedIn = _cloudGateState.value.isSignedIn
            if (user != null) {
                signingInLock.set(false)
            }
            _cloudGateState.update { state ->
                state.copy(
                    isSignedIn = user != null,
                    isAuthChecking = if (user != null) false else signingInLock.get(),
                    userProfile = profile,
                    authError = if (user != null) null else state.authError
                )
            }
            if (user != null && !prevSignedIn) {
                refreshCloudGateAndSync()
            }
        }
        authStateListener = listener
        runCatching { auth.addAuthStateListener(listener) }
    }

    fun tryBeginInteractiveSignIn(): Boolean {
        if (!signingInLock.compareAndSet(false, true)) {
            Log.w(FirebaseCloudRepository.TAG_AUTH, "Interactive Google Sign-In already in progress; ignoring duplicate click")
            return false
        }
        _cloudGateState.update { it.copy(isAuthChecking = true, authError = null) }
        return true
    }

    fun setAuthLoading(loading: Boolean) {
        if (!loading) {
            signingInLock.set(false)
        }
        _cloudGateState.update { it.copy(isAuthChecking = loading, authError = if (loading) null else it.authError) }
    }

    fun setAuthError(message: String?) {
        signingInLock.set(false)
        _cloudGateState.update { it.copy(isAuthChecking = false, authError = message) }
    }

    fun onGoogleAuthCompleted() {
        val app = getApplication<Application>()
        signingInLock.set(false)
        _cloudGateState.update {
            it.copy(
                isSignedIn = FirebaseCloudRepository.currentUser(app) != null,
                isAuthChecking = false,
                authError = null,
                userProfile = FirebaseCloudRepository.getCurrentProfile(app)
            )
        }
        refreshCloudGateAndSync()
    }

    private fun startAccessControlObserver(deviceId: String) {
        val app = getApplication<Application>()
        if (deviceId.isBlank() || FirebaseCloudRepository.currentUser(app) == null) {
            accessObserverJob?.cancel()
            accessObserverJob = null
            return
        }
        accessObserverJob?.cancel()
        accessObserverJob = viewModelScope.launch {
            FirebaseCloudRepository.observeAccessControl(deviceId, app).collect { liveResult ->
                val prevStatus = _cloudGateState.value.accessResult.gateStatus
                _cloudGateState.update {
                    it.copy(
                        accessResult = liveResult,
                        isCheckingAccess = false,
                        isCloudOffline = !liveResult.checkedFromNetwork
                    )
                }
                if (liveResult.gateStatus != AccessGateStatus.APPROVED) {
                    ProtectionFreezeManager.freezeAll(app)
                    _reconnectStatus.update { it.copy(isRunning = false) }
                    refreshSnapshot()
                } else if (prevStatus != AccessGateStatus.APPROVED && liveResult.checkedFromNetwork) {
                    ensureKeepAliveServiceSynced(app)
                    autoMergeMilletIfPermitted()
                    refreshSnapshot()
                }
            }
        }
    }

    private fun startRemoteUpdateObserver() {
        val app = getApplication<Application>()
        if (remoteUpdateObserverJob?.isActive == true) return
        remoteUpdateObserverJob = viewModelScope.launch {
            FirebaseCloudRepository.observeRemoteUpdateConfig(app).collect { remoteCfg ->
                _cloudGateState.update {
                    it.copy(
                        forceUpdateConfig = remoteCfg,
                        isCloudOffline = false
                    )
                }
                if (remoteCfg != null) {
                    LocalAlertNotifier.notifyNewAppUpdate(app, remoteCfg, isVietnameseUi())
                }
            }
        }
    }

    private fun startCloudInboxObservers(deviceId: String) {
        val app = getApplication<Application>()
        if (deviceId.isBlank() || FirebaseCloudRepository.currentUser(app) == null) {
            announcementsObserverJob?.cancel()
            announcementsObserverJob = null
            deviceMessagesObserverJob?.cancel()
            deviceMessagesObserverJob = null
            return
        }
        if (announcementsObserverJob?.isActive != true) {
            announcementsObserverJob = viewModelScope.launch {
                FirebaseCloudRepository.observeAnnouncements(app).collect { list ->
                    val lastRead = PreferencesRepository.getLastReadAnnouncementsMsSync(app)
                    val unreadItems = list.filter { item ->
                        item.createdAtMs > lastRead || (item.createdAtMs == 0L && lastRead == 0L)
                    }
                    _cloudGateState.update {
                        it.copy(
                            announcements = list,
                            unreadAnnouncementsCount = unreadItems.size
                        )
                    }
                    if (unreadItems.isNotEmpty()) {
                        val notifiedIds = PreferencesRepository.getNotifiedAnnouncementIdsSync(app)
                        val freshItems = unreadItems.filter { it.id.isNotBlank() && it.id !in notifiedIds }
                        if (freshItems.isNotEmpty()) {
                            val viewingTab = isNotificationsSheetOpen && activeNotificationsTab == 0
                            if (viewingTab) {
                                PreferencesRepository.addNotifiedAnnouncementIdsSync(app, freshItems.map { it.id })
                            } else {
                                val postedIds = mutableListOf<String>()
                                freshItems.forEach { item ->
                                    if (LocalAlertNotifier.notifyNewAnnouncement(app, item, isVietnameseUi())) {
                                        postedIds.add(item.id)
                                    }
                                }
                                if (postedIds.isNotEmpty()) {
                                    PreferencesRepository.addNotifiedAnnouncementIdsSync(app, postedIds)
                                }
                            }
                        }
                    }
                }
            }
        }
        deviceMessagesObserverJob?.cancel()
        deviceMessagesObserverJob = viewModelScope.launch {
            FirebaseCloudRepository.observeDeviceMessages(deviceId, app).collect { messages ->
                val lastRead = PreferencesRepository.getLastReadDeviceMessagesMsSync(app)
                val unreadAdminMessages = messages.filter { msg ->
                    msg.isFromAdmin && (msg.createdAtMs > lastRead || (msg.createdAtMs == 0L && lastRead == 0L))
                }
                _cloudGateState.update {
                    it.copy(
                        deviceMessages = messages,
                        unreadDeviceMessagesCount = unreadAdminMessages.size
                    )
                }
                if (unreadAdminMessages.isNotEmpty()) {
                    val notifiedIds = PreferencesRepository.getNotifiedAdminMessageIdsSync(app)
                    val freshMessages = unreadAdminMessages.filter { it.id.isNotBlank() && it.id !in notifiedIds }
                    if (freshMessages.isNotEmpty()) {
                        val viewingTab = isNotificationsSheetOpen && activeNotificationsTab == 1
                        if (viewingTab) {
                            PreferencesRepository.addNotifiedAdminMessageIdsSync(app, freshMessages.map { it.id })
                        } else {
                            val postedIds = mutableListOf<String>()
                            freshMessages.forEach { msg ->
                                if (LocalAlertNotifier.notifyNewAdminMessage(app, msg, isVietnameseUi())) {
                                    postedIds.add(msg.id)
                                }
                            }
                            if (postedIds.isNotEmpty()) {
                                PreferencesRepository.addNotifiedAdminMessageIdsSync(app, postedIds)
                            }
                        }
                    }
                }
            }
        }
    }

    fun markAnnouncementsRead() {
        val app = getApplication<Application>()
        val items = _cloudGateState.value.announcements
        val latestMs = items.maxOfOrNull { it.createdAtMs } ?: 0L
        val markTs = maxOf(System.currentTimeMillis(), latestMs)
        PreferencesRepository.setLastReadAnnouncementsMsSync(app, markTs)
        PreferencesRepository.addNotifiedAnnouncementIdsSync(app, items.map { it.id })
        _cloudGateState.update { it.copy(unreadAnnouncementsCount = 0) }
    }

    fun markDeviceMessagesRead() {
        val app = getApplication<Application>()
        val messages = _cloudGateState.value.deviceMessages
        val latestMs = messages.maxOfOrNull { it.createdAtMs } ?: 0L
        val markTs = maxOf(System.currentTimeMillis(), latestMs)
        PreferencesRepository.setLastReadDeviceMessagesMsSync(app, markTs)
        PreferencesRepository.addNotifiedAdminMessageIdsSync(
            app,
            messages.filter { it.isFromAdmin }.map { it.id }
        )
        _cloudGateState.update { it.copy(unreadDeviceMessagesCount = 0) }
    }

    fun sendDeviceMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _cloudGateState.value.isSendingInboxMessage) return
        val specs = _hardwareSpecs.value
        val profile = _cloudGateState.value.userProfile
        _cloudGateState.update { it.copy(isSendingInboxMessage = true) }
        viewModelScope.launch {
            val result = FirebaseCloudRepository.sendDeviceMessage(
                deviceId = specs.deviceId,
                text = clean,
                senderName = profile?.displayName.orEmpty(),
                senderEmail = profile?.email.orEmpty(),
                deviceRegionModel = specs.deviceRegionModel
            )
            _cloudGateState.update { it.copy(isSendingInboxMessage = false) }
            result.onSuccess {
                markDeviceMessagesRead()
                _events.emit(currentStrings().inboxSentToast)
            }.onFailure { err ->
                _events.emit(err.localizedMessage ?: "Failed to send message")
            }
        }
    }

    fun refreshLocationAndHardwareSpecs() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val specs = DeviceSpecsCollector.collect(app)
            _hardwareSpecs.value = specs
            if (FirebaseCloudRepository.currentUser(app) != null) {
                val snap = _protectionSnapshot.value
                val mtalk = _mtalkWakeResult.value
                val fcmStatusLabel = buildString {
                    if (snap.isOverallProtected) append("Protected") else append("Attention")
                    if (snap.romProfile.usesMilletTable) {
                        append(" • ${snap.coreGmsMatchedCount}/${snap.coreGmsTotalCount}")
                    }
                    if (mtalk != null) {
                        append(if (mtalk.mtalkReachable) " • mtalk ${mtalk.latencyMs}ms" else " • mtalk offline")
                    }
                }
                FirebaseCloudRepository.syncDeviceProfile(
                    specs = specs,
                    romType = "${snap.romProfile.oemDisplayName} (${snap.romProfile.romVersionLabel})",
                    fcmStatus = fcmStatusLabel,
                    gateStatus = _cloudGateState.value.accessResult.gateStatus
                )
            }
        }
    }

    fun refreshCloudGateAndSync() {
        val app = getApplication<Application>()
        FirebaseCloudRepository.ensureFirebaseInitialized(app)
        startRemoteUpdateObserver()
        viewModelScope.launch {
            val specs = DeviceSpecsCollector.collect(app)
            _hardwareSpecs.value = specs

            val updateRes = FirebaseCloudRepository.fetchRemoteUpdateConfig()
            updateRes.onSuccess { remoteCfg ->
                _cloudGateState.update {
                    it.copy(
                        forceUpdateConfig = remoteCfg,
                        isCloudOffline = false
                    )
                }
                if (remoteCfg != null) {
                    LocalAlertNotifier.notifyNewAppUpdate(app, remoteCfg, isVietnameseUi())
                }
            }.onFailure {
                _cloudGateState.update { it.copy(isCloudOffline = true) }
            }

            val user = FirebaseCloudRepository.currentUser()
            if (user == null) {
                accessObserverJob?.cancel()
                accessObserverJob = null
                announcementsObserverJob?.cancel()
                announcementsObserverJob = null
                deviceMessagesObserverJob?.cancel()
                deviceMessagesObserverJob = null
                if (PreferencesRepository.isAccessBlockedSync(app)) {
                    ProtectionFreezeManager.freezeAll(app)
                }
                _cloudGateState.update {
                    it.copy(
                        isSignedIn = false,
                        userProfile = null,
                        isCheckingAccess = false,
                        announcements = emptyList(),
                        deviceMessages = emptyList(),
                        unreadAnnouncementsCount = 0,
                        unreadDeviceMessagesCount = 0
                    )
                }
                return@launch
            }

            _cloudGateState.update {
                it.copy(
                    isSignedIn = true,
                    isCheckingAccess = true,
                    userProfile = FirebaseCloudRepository.getCurrentProfile()
                )
            }

            startAccessControlObserver(specs.deviceId)
            startCloudInboxObservers(specs.deviceId)

            val accessRes = FirebaseCloudRepository.checkAccessControl(specs)
            val persistedGate = PreferencesRepository.persistedAccessGateStatus(app)
            val resolvedAccess = accessRes.getOrElse {
                _cloudGateState.update { s -> s.copy(isCloudOffline = true) }
                _cloudGateState.value.accessResult.copy(
                    gateStatus = if (PreferencesRepository.isAccessBlockedSync(app)) {
                        persistedGate
                    } else {
                        _cloudGateState.value.accessResult.gateStatus
                    },
                    checkedFromNetwork = false
                )
            }

            _cloudGateState.update {
                it.copy(
                    accessResult = resolvedAccess,
                    isCheckingAccess = false,
                    isCloudOffline = accessRes.isFailure || updateRes.isFailure
                )
            }

            if (resolvedAccess.gateStatus != AccessGateStatus.APPROVED) {
                ProtectionFreezeManager.freezeAll(app)
                _reconnectStatus.update { it.copy(isRunning = false) }
                refreshSnapshot()
            }

            val snap = _protectionSnapshot.value
            val mtalk = _mtalkWakeResult.value
            val fcmStatusLabel = buildString {
                if (snap.isOverallProtected) append("Protected") else append("Attention")
                if (snap.romProfile.usesMilletTable) {
                    append(" • ${snap.coreGmsMatchedCount}/${snap.coreGmsTotalCount}")
                }
                if (mtalk != null) {
                    append(if (mtalk.mtalkReachable) " • mtalk ${mtalk.latencyMs}ms" else " • mtalk offline")
                }
            }

            FirebaseCloudRepository.syncDeviceProfile(
                specs = specs,
                romType = "${snap.romProfile.oemDisplayName} (${snap.romProfile.romVersionLabel})",
                fcmStatus = fcmStatusLabel,
                gateStatus = resolvedAccess.gateStatus
            ).onSuccess {
                _cloudGateState.update { it.copy(isCloudOffline = false) }
            }
        }
    }

    fun signOutCloud(context: Context) {
        val deviceId = _hardwareSpecs.value.deviceId
        signingInLock.set(false)
        accessObserverJob?.cancel()
        accessObserverJob = null
        announcementsObserverJob?.cancel()
        announcementsObserverJob = null
        deviceMessagesObserverJob?.cancel()
        deviceMessagesObserverJob = null
        viewModelScope.launch {
            FirebaseCloudRepository.signOut(context, deviceId)
            _cloudGateState.update {
                it.copy(
                    isSignedIn = false,
                    isAuthChecking = false,
                    isCheckingAccess = false,
                    userProfile = null,
                    authError = null,
                    announcements = emptyList(),
                    deviceMessages = emptyList(),
                    unreadAnnouncementsCount = 0,
                    unreadDeviceMessagesCount = 0
                )
            }
        }
    }

    fun startForceUpdateDownload() {
        val cfg = _cloudGateState.value.forceUpdateConfig ?: return
        if (_otaUpdateState.value is OtaUpdateState.Downloading) return
        val app = getApplication<Application>()
        viewModelScope.launch {
            _otaUpdateState.value = OtaUpdateState.Checking
            val targetUrl = cfg.resolveDownloadUrl(BuildConfig.FLAVOR)
            val verName = cfg.latestVersionName.ifBlank { cfg.latestVersionCode.toString() }
            val expectedApkName = if (BuildConfig.FLAVOR.equals("android14", ignoreCase = true)) {
                "FCM-xTer-v$verName-android14-compat.apk"
            } else {
                "FCM-xTer-v$verName.apk"
            }
            val releaseForDownload = if (targetUrl.endsWith(".apk", ignoreCase = true)) {
                GitHubReleaseInfo(
                    tagName = "v$verName",
                    normalizedVersion = verName.removePrefix("v"),
                    releaseName = "FCM xTer v$verName",
                    changelog = cfg.message,
                    apkName = expectedApkName,
                    apkDownloadUrl = targetUrl,
                    apkSizeBytes = 0L,
                    htmlUrl = targetUrl
                )
            } else {
                val latestRes = GitHubUpdateManager.fetchLatestRelease()
                latestRes.getOrNull()?.takeIf { it.apkDownloadUrl.isNotBlank() } ?: GitHubReleaseInfo(
                    tagName = "v$verName",
                    normalizedVersion = verName.removePrefix("v"),
                    releaseName = "FCM xTer v$verName",
                    changelog = cfg.message,
                    apkName = expectedApkName,
                    apkDownloadUrl = targetUrl,
                    apkSizeBytes = 0L,
                    htmlUrl = targetUrl
                )
            }

            if (releaseForDownload.apkDownloadUrl.isBlank()) {
                _otaUpdateState.value = OtaUpdateState.Error("${currentStrings().updateErrorPrefix}Missing APK URL")
                return@launch
            }

            _otaUpdateState.value = OtaUpdateState.Downloading(releaseForDownload, 0f, 0L, 0L)
            val downloadRes = GitHubUpdateManager.downloadApk(
                context = app,
                release = releaseForDownload
            ) { progress, downloaded, total ->
                _otaUpdateState.value = OtaUpdateState.Downloading(
                    release = releaseForDownload,
                    progress = progress,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }
            downloadRes.onSuccess { apkFile ->
                _otaUpdateState.value = OtaUpdateState.ReadyToInstall(releaseForDownload, apkFile)
                GitHubUpdateManager.launchApkInstaller(app, apkFile)
            }.onFailure { err ->
                _otaUpdateState.value = OtaUpdateState.Error(
                    "${currentStrings().updateErrorPrefix}${err.localizedMessage ?: "Download failed"}"
                )
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
        if (tab == MainTab.SetEdit && _setEditState.value.settingsList.isEmpty()) {
            loadSettingsForCurrentTable()
        }
    }

    fun updateSearchQuery(query: String) {
        _homeState.update { it.copy(searchQuery = query) }
    }

    fun toggleShowSystemApps() {
        _homeState.update { it.copy(showSystemApps = !it.showSystemApps) }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            _homeState.update { it.copy(isLoadingApps = true) }
            val app = getApplication<Application>()
            val (apps, gmsStatus) = withContext(Dispatchers.IO) {
                SystemProtectionHelper.getInstalledLaunchableApps(app) to
                    SystemProtectionHelper.checkGmsAndLocationStatus(app)
            }
            _homeState.update {
                it.copy(
                    apps = apps,
                    isLoadingApps = false,
                    gmsStatus = gmsStatus
                )
            }
        }
    }

    fun togglePackage(packageName: String) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        viewModelScope.launch {
            val currentSelected = preferences.value.selectedPackages
            val (success, nextSelected) = SystemProtectionHelper.togglePackageInMillet(
                app,
                packageName,
                currentSelected
            )
            prefsRepo.setSelectedPackages(nextSelected)
            refreshSnapshot()
            val msg = if (success) {
                currentStrings().instantMilletUpdatedToast
            } else {
                currentStrings().heroNeedsAttentionDesc
            }
            _events.emit(msg)
        }
    }

    fun launchFcmDiagnostics() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        val success = SystemProtectionHelper.launchFcmDiagnostics(app)
        viewModelScope.launch {
            val result = SystemProtectionHelper.wakeFcmAndProbeMtalk(app)
            _mtalkWakeResult.value = result
            if (success) {
                val msg = if (result.mtalkReachable) {
                    currentStrings().mtalkReachableStatus(result.latencyMs)
                } else {
                    currentStrings().fcmWakeSentToast
                }
                _events.emit(msg)
            } else {
                _events.emit(currentStrings().fcmDiagnosticsMissingToast)
            }
        }
    }

    fun wakeFcmAndProbe(withVpnPulse: Boolean = true, emitToast: Boolean = true) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        if (_reconnectStatus.value.isRunning) return

        viewModelScope.launch {
            val str = currentStrings()
            val externalVpn = SystemProtectionHelper.isExternalVpnActive(app)
            val allowPulse = withVpnPulse && !externalVpn
            val isPrepared = if (allowPulse) FcmNetworkPulseVpnService.isPrepared(app) else false
            val trailParts = mutableListOf<String>()

            _reconnectStatus.update {
                it.copy(
                    isRunning = true,
                    stage = if (allowPulse && isPrepared) {
                        ReconnectPipelineStage.STAGE_1_VPN_PULSE
                    } else {
                        ReconnectPipelineStage.STAGE_2_GMS_WAKE
                    },
                    currentStatusLine = if (allowPulse && isPrepared) {
                        str.reconnectStage1VpnPulse
                    } else {
                        str.reconnectStage2GmsWake
                    },
                    completedTrail = if (externalVpn) str.externalVpnSafeWakeStatus else "",
                    vpnPrepared = isPrepared,
                    externalVpnActive = externalVpn,
                    shizukuRunning = SystemProtectionHelper.isShizukuRunning(),
                    shizukuGranted = SystemProtectionHelper.isShizukuGranted()
                )
            }

            val result = SystemProtectionHelper.runAggressiveFcmReconnectPipeline(
                context = app,
                selectedPackages = preferences.value.selectedPackages,
                allowVpnPulse = allowPulse
            ) { stage ->
                val curStr = currentStrings()
                val stageText = when (stage) {
                    ReconnectPipelineStage.STAGE_1_VPN_PULSE -> {
                        trailParts.add(curStr.reconnectStage1VpnPulse.removeSuffix("..."))
                        curStr.reconnectStage1VpnPulse
                    }
                    ReconnectPipelineStage.STAGE_2_GMS_WAKE -> {
                        if (externalVpn) {
                            trailParts.add(curStr.externalVpnSafeWakeStatus)
                        } else {
                            trailParts.add(curStr.reconnectTrailReset)
                        }
                        curStr.reconnectStage2GmsWake
                    }
                    ReconnectPipelineStage.STAGE_3_SHIZUKU_WAKE -> {
                        trailParts.add("Shizuku")
                        curStr.reconnectStage3Shizuku
                    }
                    ReconnectPipelineStage.PROBING_MTALK -> curStr.reconnectProbingMtalk
                    ReconnectPipelineStage.COMPLETED, ReconnectPipelineStage.IDLE -> ""
                }
                if (stageText.isNotEmpty()) {
                    _reconnectStatus.update {
                        it.copy(
                            isRunning = true,
                            stage = stage,
                            currentStatusLine = stageText,
                            completedTrail = trailParts.joinToString(" -> ")
                        )
                    }
                }
            }

            _mtalkWakeResult.value = result
            val finalStrings = currentStrings()
            val finalOutcome = if (result.mtalkReachable) {
                finalStrings.mtalkReachableStatus(result.latencyMs)
            } else {
                finalStrings.mtalkUnreachableStatus
            }
            val fullTrail = if (externalVpn || result.externalVpnDetected) {
                "${finalStrings.externalVpnSafeWakeStatus} -> $finalOutcome"
            } else {
                (trailParts + finalOutcome).joinToString(" -> ")
            }

            _reconnectStatus.update {
                it.copy(
                    isRunning = false,
                    stage = ReconnectPipelineStage.COMPLETED,
                    currentStatusLine = if (externalVpn || result.externalVpnDetected) {
                        finalStrings.externalVpnSafeWakeStatus
                    } else {
                        finalOutcome
                    },
                    completedTrail = fullTrail,
                    vpnPrepared = if (!externalVpn) FcmNetworkPulseVpnService.isPrepared(app) else false,
                    vpnPulseExecuted = result.vpnPulseExecuted,
                    externalVpnActive = externalVpn || result.externalVpnDetected,
                    gmsServicesPoked = result.gmsServicesPoked,
                    shizukuRunning = SystemProtectionHelper.isShizukuRunning(),
                    shizukuGranted = SystemProtectionHelper.isShizukuGranted(),
                    shizukuExecuted = result.shizukuExecuted
                )
            }
            refreshSnapshot()

            if (emitToast) {
                val msg = when {
                    externalVpn || result.externalVpnDetected -> finalStrings.externalVpnSafeWakeStatus
                    result.mtalkReachable -> "${finalStrings.mtalkReachableStatus(result.latencyMs)} • ${finalStrings.fcmWakeSentToast}"
                    else -> finalStrings.fcmWakeSentToast
                }
                _events.emit(msg)
            }
        }
    }

    fun openGmsBatterySettings() {
        SystemProtectionHelper.openGmsBatteryAndLocationSettings(getApplication())
    }

    fun openOemAutostartSettings() {
        val app = getApplication<Application>()
        val romType = _protectionSnapshot.value.romProfile.romType
        com.xter.fcmxter.system.ChineseRomEngine.openOemAutostartSettings(app, romType)
    }

    fun openOemBackgroundPowerSettings() {
        val app = getApplication<Application>()
        val romType = _protectionSnapshot.value.romProfile.romType
        com.xter.fcmxter.system.ChineseRomEngine.openOemBackgroundPowerSettings(app, romType)
    }

    fun openAppDetails(packageName: String) {
        SystemProtectionHelper.openAppDetailsSettings(getApplication(), packageName)
    }

    // --- SetEdit Tab Methods ---

    fun selectSetEditTable(table: SettingTable) {
        _setEditState.update { it.copy(selectedTable = table) }
        loadSettingsForCurrentTable()
    }

    fun updateSetEditSearch(query: String) {
        _setEditState.update { it.copy(searchQuery = query) }
    }

    fun openEditSettingDialog(item: SettingItem) {
        _setEditState.update { it.copy(editingItem = item) }
    }

    fun closeEditSettingDialog() {
        _setEditState.update { it.copy(editingItem = null) }
    }

    fun openAddSettingDialog() {
        _setEditState.update { it.copy(isAddDialogOpen = true) }
    }

    fun closeAddSettingDialog() {
        _setEditState.update { it.copy(isAddDialogOpen = false) }
    }

    fun saveSetting(table: SettingTable, name: String, value: String) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            closeEditSettingDialog()
            closeAddSettingDialog()
            return
        }
        viewModelScope.launch {
            val ok = SetEditRepository.putSetting(app, table, name, value)
            if (ok) {
                _events.emit(currentStrings().setEditWriteSuccess)
                loadSettingsForCurrentTable()
                refreshSnapshot()
            } else {
                _events.emit(currentStrings().setEditWriteFailed)
            }
            closeEditSettingDialog()
            closeAddSettingDialog()
        }
    }

    fun deleteSetting(table: SettingTable, name: String) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            closeEditSettingDialog()
            return
        }
        viewModelScope.launch {
            val ok = SetEditRepository.deleteSetting(app, table, name)
            if (ok) {
                _events.emit(currentStrings().setEditWriteSuccess)
                loadSettingsForCurrentTable()
                refreshSnapshot()
            } else {
                _events.emit(currentStrings().setEditWriteFailed)
            }
            closeEditSettingDialog()
        }
    }

    fun loadSettingsForCurrentTable() {
        viewModelScope.launch {
            _setEditState.update { it.copy(isLoading = true) }
            val app = getApplication<Application>()
            val table = _setEditState.value.selectedTable
            val list = SetEditRepository.loadSettings(app, table)
            val writeSettings = SystemProtectionHelper.hasWriteSettings(app)
            val writeSecure = SystemProtectionHelper.hasWriteSecureSettings(app)
            _setEditState.update {
                it.copy(
                    settingsList = list,
                    isLoading = false,
                    writeSettingsGranted = writeSettings,
                    writeSecureGranted = writeSecure
                )
            }
        }
    }

    // --- System / Protection Methods ---

    fun refreshSnapshot() {
        val app = getApplication<Application>()
        val keepAlivePersisted = PreferencesRepository.isKeepAliveEnabledSync(app) ||
            preferences.value.persistentNotificationEnabled
        val autoProtectionEnabled = preferences.value.autoProtectionEnabled
        viewModelScope.launch {
            val bundle = withContext(Dispatchers.IO) {
                val snap = SystemProtectionHelper.getProtectionSnapshot(
                    context = app,
                    autoProtectionEnabled = autoProtectionEnabled,
                    persistentNotificationActive = keepAlivePersisted || FcmKeepAliveService.isRunning
                )
                val gms = SystemProtectionHelper.checkGmsAndLocationStatus(app)
                val vpn = SystemProtectionHelper.isExternalVpnActive(app)
                val shizRunning = SystemProtectionHelper.isShizukuRunning()
                val shizGranted = SystemProtectionHelper.isShizukuGranted()
                val shieldState = UsbDebugShieldUiState(
                    enabled = PreferencesRepository.isUsbDebugShieldEnabledSync(app),
                    forceDarkEnabled = PreferencesRepository.isForceDarkPerAppEnabledSync(app),
                    forceDarkActive = PreferencesRepository.isForceDarkActiveSync(app),
                    selectedPackages = PreferencesRepository.getUsbDebugShieldPackagesSync(app),
                    usageStatsGranted = UsbDebugShieldManager.hasUsageStatsPermission(app),
                    writeSecureGranted = UsbDebugShieldManager.hasWriteSecureSettings(app),
                    shizukuGranted = shizGranted,
                    isCurrentlyShielded = PreferencesRepository.isUsbDebugCurrentlyShieldedSync(app)
                )
                val geminiState = GeminiHubUiState(
                    circleToSearchEnabled = PreferencesRepository.isCircleToSearchEnabledSync(app),
                    cornerSwipeEnabled = PreferencesRepository.isCornerSwipeEnabledSync(app),
                    cornerOverlayBarEnabled = PreferencesRepository.isCornerOverlayBarEnabledSync(app),
                    cornerOverlayBarRunning = GeminiOverlayBarService.isRunning,
                    assistantAutoRebindEnabled = PreferencesRepository.isAssistantAutoRebindEnabledSync(app),
                    currentAssistantValue = GeminiAssistantController.getCurrentAssistantValue(app),
                    powerButtonOverrideEnabled = PreferencesRepository.isPowerButtonGeminiEnabledSync(app),
                    eventLogServiceRunning = GeminiEventLogService.isRunning,
                    shizukuRunning = shizRunning,
                    shizukuGranted = shizGranted,
                    writeSecureGranted = SystemProtectionHelper.hasWriteSecureSettings(app),
                    readLogsGranted = ShizukuShellHelper.hasReadLogsPermission(app),
                    overlayGranted = ShizukuShellHelper.hasOverlayPermission(app),
                    usageStatsGranted = UsbDebugShieldManager.hasUsageStatsPermission(app),
                    isRebindingAssistant = _geminiHubState.value.isRebindingAssistant
                )
                SnapshotBundle(snap, gms, vpn, shizRunning, shizGranted, shieldState, geminiState)
            }
            _protectionSnapshot.value = bundle.snapshot
            _homeState.update { it.copy(gmsStatus = bundle.gmsStatus) }
            _reconnectStatus.update {
                it.copy(
                    externalVpnActive = bundle.vpnActive,
                    shizukuRunning = bundle.shizukuRunning,
                    shizukuGranted = bundle.shizukuGranted
                )
            }
            _usbDebugShieldState.value = bundle.usbDebugShieldState
            _geminiHubState.value = bundle.geminiHubState
        }
    }

    private data class SnapshotBundle(
        val snapshot: DeviceProtectionSnapshot,
        val gmsStatus: GmsDiagnosticStatus,
        val vpnActive: Boolean,
        val shizukuRunning: Boolean,
        val shizukuGranted: Boolean,
        val usbDebugShieldState: UsbDebugShieldUiState,
        val geminiHubState: GeminiHubUiState
    )

    fun toggleAutoProtection(enabled: Boolean) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        viewModelScope.launch {
            prefsRepo.setAutoProtectionEnabled(enabled)
            if (enabled) {
                if (ChineseRomEngine.detectRomProfile().usesMilletTable) {
                    withContext(Dispatchers.IO) {
                        SystemProtectionHelper.writeMilletWhitelist(
                            app,
                            preferences.value.selectedPackages
                        )
                    }
                }
                ProtectionSyncWorker.schedule(app)
                WatchdogJobService.schedule(app)
                FcmGuardJobService.schedule(app)
            } else {
                ProtectionSyncWorker.cancel(app)
            }
            refreshSnapshot()
        }
    }

    fun togglePersistentNotification(enabled: Boolean) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            ProtectionFreezeManager.freezeAll(app)
            return
        }
        PreferencesRepository.setKeepAliveEnabledSync(app, enabled)
        viewModelScope.launch {
            prefsRepo.setPersistentNotificationEnabled(enabled)
            if (enabled) {
                WatchdogJobService.schedule(app)
                FcmGuardJobService.schedule(app)
                FcmKeepAliveService.start(app)
                FcmGuardService.start(app)
            } else {
                FcmKeepAliveService.stop(app)
                if (!PreferencesRepository.isAnyBackgroundGuardNeededSync(app)) {
                    FcmGuardService.stop(app)
                    FcmGuardJobService.cancel(app)
                    WatchdogJobService.cancel(app)
                }
            }
            refreshSnapshot()
        }
    }

    fun toggleUsbDebugShield(enabled: Boolean) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) {
            ProtectionFreezeManager.freezeAll(app)
            return
        }
        PreferencesRepository.setUsbDebugShieldEnabledSync(app, enabled)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (enabled) {
                    WatchdogJobService.schedule(app)
                    FcmGuardJobService.schedule(app)
                    AppHideWatchService.start(app)
                    UsbDebugShieldManager.checkAndApplyOnce(app)
                } else {
                    UsbDebugShieldManager.restoreIfShielded(app)
                    if (!PreferencesRepository.isForceDarkPerAppEnabledSync(app)) {
                        AppHideWatchService.stop(app)
                    }
                    if (!PreferencesRepository.isAnyBackgroundGuardNeededSync(app)) {
                        FcmGuardService.stop(app)
                        FcmGuardJobService.cancel(app)
                        WatchdogJobService.cancel(app)
                    }
                }
            }
            refreshSnapshot()
            if (enabled && !UsbDebugShieldManager.hasUsageStatsPermission(app)) {
                _events.emit(
                    if (isVietnameseUi()) {
                        "Vui lòng cấp Quyền sử dụng để tự động ẩn USB Debug"
                    } else {
                        "Please grant Usage Access to enable USB Debug auto-hide"
                    }
                )
            }
        }
    }

    fun toggleForceDarkPerApp(enabled: Boolean) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        PreferencesRepository.setForceDarkPerAppEnabledSync(app, enabled)
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (enabled) {
                    AppHideWatchService.start(app)
                    FcmGuardJobService.schedule(app)
                    UsbDebugShieldManager.checkAndApplyOnce(app)
                } else {
                    UsbDebugShieldManager.restoreIfShielded(app)
                    if (!PreferencesRepository.isUsbDebugShieldEnabledSync(app)) {
                        AppHideWatchService.stop(app)
                    }
                }
            }
            refreshSnapshot()
            if (enabled && !ShizukuShellHelper.isShizukuGranted()) {
                _events.emit(
                    if (isVietnameseUi()) {
                        "Cần cấp quyền Shizuku để tự động bật Force Dark theo app"
                    } else {
                        "Grant Shizuku permission to enable per-app Force Dark Mode"
                    }
                )
            }
        }
    }

    fun toggleUsbDebugShieldPackage(packageName: String) {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        val current = PreferencesRepository.getUsbDebugShieldPackagesSync(app).toMutableSet()
        if (!current.add(packageName)) {
            current.remove(packageName)
        }
        PreferencesRepository.setUsbDebugShieldPackagesSync(app, current)
        _usbDebugShieldState.update { it.copy(selectedPackages = current.toSet()) }
        viewModelScope.launch(Dispatchers.IO) {
            if (PreferencesRepository.isUsbDebugShieldEnabledSync(app) ||
                PreferencesRepository.isForceDarkPerAppEnabledSync(app)
            ) {
                UsbDebugShieldManager.checkAndApplyOnce(app)
            }
        }
    }

    fun openUsageAccessSettings() {
        UsbDebugShieldManager.openUsageAccessSettings(getApplication())
    }

    fun restoreUsbDebugShieldNow() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                UsbDebugShieldManager.restoreIfShielded(app)
            }
            refreshSnapshot()
            _events.emit(
                if (restored) {
                    if (isVietnameseUi()) "Đã khôi phục cài đặt USB Debug / Force Dark" else "USB Debug & Force Dark restored"
                } else {
                    if (isVietnameseUi()) "Không thể khôi phục (thiếu quyền WRITE_SECURE / Shizuku)" else "Unable to restore (missing WRITE_SECURE / Shizuku)"
                }
            )
        }
    }

    // --- Gemini & Assistant Hub Methods ---

    fun toggleCircleToSearch(enabled: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                GeminiAssistantController.applyCircleToSearchSetting(app, enabled)
            }
            refreshSnapshot()
            if (!ok) {
                _events.emit(
                    if (isVietnameseUi()) {
                        "Đã lưu tùy chọn — cấp Shizuku/WRITE_SECURE hoặc bật thủ công trong Cài đặt cử chỉ"
                    } else {
                        "Saved — grant Shizuku/WRITE_SECURE or toggle manually in Gesture Settings"
                    }
                )
            }
        }
    }

    fun triggerCircleToSearchNow() {
        val app = getApplication<Application>()
        val ok = GeminiAssistantController.triggerCircleToSearch(app)
        if (!ok) {
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Không tìm thấy Google / Circle to Search trên máy" else "Google / Circle to Search not found"
                )
            }
        }
    }

    fun toggleCornerSwipe(enabled: Boolean) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                GeminiAssistantController.applyCornerSwipeSetting(app, enabled)
            }
            refreshSnapshot()
            if (!ok) {
                _events.emit(
                    if (isVietnameseUi()) {
                        "ROM có thể ẩn cử chỉ gốc — hãy bật Thanh phủ góc màn hình ẩn hoặc cấp Shizuku"
                    } else {
                        "ROM may hide native swipe — enable Invisible Corner Overlay Bar or grant Shizuku"
                    }
                )
            }
        }
    }

    fun toggleCornerOverlayBar(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled && !ShizukuShellHelper.hasOverlayPermission(app)) {
            ShizukuShellHelper.openOverlaySettings(app)
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Vui lòng cấp quyền Hiển thị trên ứng dụng khác" else "Please grant Draw Over Other Apps permission"
                )
            }
            return
        }
        PreferencesRepository.setCornerOverlayBarEnabledSync(app, enabled)
        if (enabled) {
            FcmGuardJobService.schedule(app)
            GeminiOverlayBarService.start(app)
        } else {
            GeminiOverlayBarService.stop(app)
        }
        refreshSnapshot()
    }

    fun openOverlayPermissionSettings() {
        ShizukuShellHelper.openOverlaySettings(getApplication())
    }

    fun openOemGestureSettings() {
        GeminiAssistantController.openOemNavigationGestureSettings(getApplication())
    }

    fun runAssistantRebindNow() {
        val app = getApplication<Application>()
        if (_geminiHubState.value.isRebindingAssistant) return
        _geminiHubState.update { it.copy(isRebindingAssistant = true) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ShizukuShellHelper.rebindGoogleAssistant(app)
            }
            _geminiHubState.update { it.copy(isRebindingAssistant = false) }
            refreshSnapshot()
            _events.emit(
                if (ok) {
                    if (isVietnameseUi()) "Đã khôi phục Gemini Bối cảnh trên màn hình (none → Google)" else "Gemini screen context restored (none → Google)"
                } else {
                    if (isVietnameseUi()) "Cần quyền WRITE_SECURE_SETTINGS hoặc Shizuku để re-bind" else "Requires WRITE_SECURE_SETTINGS or Shizuku to rebind"
                }
            )
        }
    }

    fun toggleAssistantAutoRebind(enabled: Boolean) {
        val app = getApplication<Application>()
        PreferencesRepository.setAssistantAutoRebindEnabledSync(app, enabled)
        if (enabled) {
            FcmGuardJobService.schedule(app)
            AssistantRebindJobService.scheduleImmediate(app, 2_000L)
        } else {
            AssistantRebindJobService.cancel(app)
        }
        refreshSnapshot()
    }

    fun openVoiceInputSettings() {
        ShizukuShellHelper.openVoiceInputSettings(getApplication())
    }

    fun togglePowerButtonOverride(enabled: Boolean) {
        val app = getApplication<Application>()
        if (enabled && !ShizukuShellHelper.hasReadLogsPermission(app)) {
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Cần quyền READ_LOGS (cấp nhanh qua Shizuku hoặc Wireless ADB)" else "Requires READ_LOGS (grant via Shizuku or Wireless ADB)"
                )
            }
            return
        }
        PreferencesRepository.setPowerButtonGeminiEnabledSync(app, enabled)
        if (enabled) {
            FcmGuardJobService.schedule(app)
            GeminiEventLogService.start(app)
        } else {
            GeminiEventLogService.stop(app)
        }
        refreshSnapshot()
    }

    fun openOemPowerButtonSettings() {
        GeminiAssistantController.openOemPowerButtonSettings(getApplication())
    }

    fun requestAddGeminiTile() {
        val app = getApplication<Application>()
        val ok = GeminiAssistantController.requestAddQuickSettingsTile(
            app,
            GeminiShortcutTileService::class.java,
            app.getString(com.xter.fcmxter.R.string.qs_tile_gemini_label),
            com.xter.fcmxter.R.drawable.ic_gemini
        )
        if (!ok) {
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Kéo thanh Trung tâm điều khiển → Chỉnh sửa → Thêm ô Gemini" else "Pull down Control Center → Edit → Add Gemini tile"
                )
            }
        }
    }

    fun requestAddCircleTile() {
        val app = getApplication<Application>()
        val ok = GeminiAssistantController.requestAddQuickSettingsTile(
            app,
            CircleToSearchTileService::class.java,
            app.getString(com.xter.fcmxter.R.string.qs_tile_circle_label),
            com.xter.fcmxter.R.drawable.ic_search
        )
        if (!ok) {
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Kéo thanh Trung tâm điều khiển → Chỉnh sửa → Thêm ô Circle to Search" else "Pull down Control Center → Edit → Add Circle to Search tile"
                )
            }
        }
    }

    fun requestAddKeepAliveTile() {
        val app = getApplication<Application>()
        val ok = GeminiAssistantController.requestAddQuickSettingsTile(
            app,
            KeepAliveTileService::class.java,
            app.getString(com.xter.fcmxter.R.string.qs_tile_keepalive_label),
            com.xter.fcmxter.R.drawable.ic_stat_bell
        )
        if (!ok) {
            viewModelScope.launch {
                _events.emit(
                    if (isVietnameseUi()) "Kéo thanh Trung tâm điều khiển → Chỉnh sửa → Thêm ô FCM xTer" else "Pull down Control Center → Edit → Add FCM xTer tile"
                )
            }
        }
    }

    fun requestShizukuPermission() {
        ShizukuShellHelper.requestShizukuPermission()
    }

    fun grantAllPermissionsViaShizuku() {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                ShizukuShellHelper.grantAllSelfPermissionsViaShizuku(app)
            }
            refreshSnapshot()
            _events.emit(
                if (ok) {
                    if (isVietnameseUi()) "Đã tự cấp quyền WRITE_SECURE, READ_LOGS, Usage & Overlay qua Shizuku" else "Granted WRITE_SECURE, READ_LOGS, Usage & Overlay via Shizuku"
                } else {
                    if (isVietnameseUi()) "Không thể cấp quyền — kiểm tra Shizuku đã chạy và cấp phép" else "Failed — verify Shizuku is running and authorized"
                }
            )
        }
    }

    fun setLanguage(languageCode: String) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(languageCode)
        }
    }

    fun openManageWriteSettings() {
        val app = getApplication<Application>()
        if (SystemProtectionHelper.isXiaomiDevice()) {
            SystemProtectionHelper.openHyperOsUnifiedPermissionEditor(app)
        } else {
            SystemProtectionHelper.openManageWriteSettings(app)
        }
    }

    fun openFullPermissionsSheet() {
        SystemProtectionHelper.openHyperOsUnifiedPermissionEditor(getApplication())
    }

    fun requestIgnoreBatteryOptimizations() {
        SystemProtectionHelper.requestIgnoreBatteryOptimizations(getApplication())
    }

    fun copyMilletWhitelistToClipboard() {
        val app = getApplication<Application>()
        val raw = SystemProtectionHelper.readMilletNoRestrict(app)
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("MILLET_NO_RESTRICT_APP", raw))
        viewModelScope.launch {
            _events.emit(currentStrings().copiedWhitelistToast)
        }
    }

    fun dismissDiagnosticSheet() {
        _showDiagnosticSheet.value = null
    }

    fun runMilletViaShizuku() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        viewModelScope.launch {
            val str = currentStrings()
            if (SystemProtectionHelper.isShizukuGranted()) {
                val ok = withContext(Dispatchers.IO) {
                    SetEditSettingsHelper.runShizukuImmediateWake(app)
                }
                refreshSnapshot()
                if (ok && SystemProtectionHelper.hasAllMandatoryCorePackages(app)) {
                    _showDiagnosticSheet.value = null
                    _events.emit(str.diagnosticShizukuSuccessToast)
                } else {
                    _events.emit(str.diagnosticShizukuNotReadyToast)
                }
            } else if (SystemProtectionHelper.isShizukuRunning()) {
                SystemProtectionHelper.requestShizukuPermissionIfRunning()
                _events.emit(str.diagnosticShizukuNotReadyToast)
            } else {
                _events.emit(str.diagnosticShizukuNotReadyToast)
            }
        }
    }

    fun openShizukuApp() {
        SetEditSettingsHelper.openShizukuApp(getApplication())
    }

    fun copyAdbCommandToClipboard() {
        val app = getApplication<Application>()
        val cmd = SetEditSettingsHelper.generateAdbCommand(app)
        runCatching {
            val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("ADB_MILLET_CMD", cmd))
        }
        viewModelScope.launch {
            _events.emit(currentStrings().diagnosticAdbCopiedToast)
        }
    }

    fun enforceProtectionNow() {
        val app = getApplication<Application>()
        if (PreferencesRepository.isAccessBlockedSync(app)) return
        viewModelScope.launch {
            val romProfile = ChineseRomEngine.detectRomProfile()
            val str = currentStrings()

            if (!romProfile.usesMilletTable) {
                val canWrite = SystemProtectionHelper.hasWriteSettings(app)
                if (!canWrite) {
                    openManageWriteSettings()
                    _events.emit(str.heroNeedsAttentionDesc)
                    return@launch
                }
                val wakeResult = SystemProtectionHelper.wakeFcmAndProbeMtalk(app)
                _mtalkWakeResult.value = wakeResult
                refreshSnapshot()
                val msg = if (wakeResult.mtalkReachable) {
                    "${romProfile.oemDisplayName} • ${str.mtalkReachableStatus(wakeResult.latencyMs)}"
                } else {
                    "${romProfile.oemDisplayName} • Keep-Alive OK"
                }
                _events.emit(msg)
                return@launch
            }

            val canWrite = SystemProtectionHelper.canSelfMaintainWhitelist(app)

            withContext(Dispatchers.IO) {
                SetEditSettingsHelper.writeMilletWhitelist(
                    app,
                    preferences.value.selectedPackages
                )
            }
            // Wait 300ms so the 250ms anti-strip verification & auto-heal finishes before evaluating final read-back
            delay(300L)
            val verifiedAfterDelay = withContext(Dispatchers.IO) {
                val readBack = SetEditSettingsHelper.readSystemSettingDirect(
                    app,
                    SetEditSettingsHelper.MILLET_KEY
                )
                SystemProtectionHelper.verifyMilletReadBack(
                    writeAttempted = true,
                    writtenValue = readBack,
                    readBackValue = readBack
                )
            }
            val wakeResult = SystemProtectionHelper.wakeFcmAndProbeMtalk(app)
            _mtalkWakeResult.value = wakeResult
            refreshSnapshot()

            if (verifiedAfterDelay.allCoreVerified) {
                val msg = if (wakeResult.mtalkReachable) {
                    "${str.protectNowSuccessToast} • ${str.mtalkReachableStatus(wakeResult.latencyMs)}"
                } else {
                    str.protectNowSuccessToast
                }
                _events.emit(msg)
            } else if (!canWrite) {
                openManageWriteSettings()
                _events.emit(str.heroNeedsAttentionDesc)
            } else {
                val showFallback = !SystemProtectionHelper.hasWriteSecureSettings(app) &&
                    !SystemProtectionHelper.isShizukuGranted()
                if (showFallback && _protectionSnapshot.value.romProfile.usesMilletTable) {
                    _showDiagnosticSheet.value = SetEditSettingsHelper.generateAdbCommand(app)
                }
                val partial = str.gmsLocationMissingBadge(
                    verifiedAfterDelay.coreGmsFoundCount,
                    verifiedAfterDelay.coreGmsTotalCount
                )
                _events.emit(partial)
            }
        }
    }

    fun saveDonateQrToGallery() {
        val app = getApplication<Application>()
        val ok = com.xter.fcmxter.ui.screens.saveQrBitmapToGallery(app)
        viewModelScope.launch {
            if (ok) {
                _events.emit(currentStrings().qrSavedSuccess("Pictures/"))
            } else {
                _events.emit(currentStrings().qrSavedError)
            }
        }
    }

    fun emitToastMessage(msg: String) {
        viewModelScope.launch {
            _events.emit(msg)
        }
    }

    fun toggleTheme() {
        viewModelScope.launch {
            prefsRepo.setIsDarkTheme(!preferences.value.isDarkTheme)
        }
    }

    fun setAppLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            prefsRepo.setAppLanguage(lang.code)
        }
    }

    // --- GitHub OTA Updater Methods ---

    fun checkForUpdates(isManual: Boolean = true) {
        if (_otaUpdateState.value is OtaUpdateState.Checking ||
            _otaUpdateState.value is OtaUpdateState.Downloading
        ) {
            return
        }
        viewModelScope.launch {
            if (isManual) {
                _otaUpdateState.value = OtaUpdateState.Checking
            }
            val result = GitHubUpdateManager.fetchLatestRelease()
            result.onSuccess { release ->
                if (GitHubUpdateManager.isNewerVersion(release.tagName)) {
                    _otaUpdateState.value = OtaUpdateState.UpdateAvailable(release)
                    _showUpdateDialog.value = true
                } else {
                    if (isManual) {
                        _otaUpdateState.value = OtaUpdateState.UpToDate(
                            com.xter.fcmxter.BuildConfig.VERSION_NAME
                        )
                        _events.emit(currentStrings().updateUpToDateLabel)
                    } else {
                        _otaUpdateState.value = OtaUpdateState.Idle
                    }
                }
            }.onFailure { err ->
                if (isManual) {
                    val msg = "${currentStrings().updateErrorPrefix}${err.localizedMessage ?: "Network error"}"
                    _otaUpdateState.value = OtaUpdateState.Error(msg)
                    _events.emit(msg)
                } else {
                    _otaUpdateState.value = OtaUpdateState.Idle
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun openUpdatePromptFromNotification() {
        val cfg = _cloudGateState.value.forceUpdateConfig
        val currentState = _otaUpdateState.value
        if (currentState !is OtaUpdateState.UpdateAvailable &&
            currentState !is OtaUpdateState.Downloading &&
            currentState !is OtaUpdateState.ReadyToInstall &&
            cfg != null &&
            cfg.latestVersionCode > BuildConfig.VERSION_CODE.toLong()
        ) {
            val verName = cfg.latestVersionName
                .trim()
                .removePrefix("v")
                .removePrefix("V")
                .ifBlank { cfg.latestVersionCode.toString() }
            val targetUrl = cfg.resolveDownloadUrl(BuildConfig.FLAVOR)
            val expectedApkName = if (BuildConfig.FLAVOR.equals("android14", ignoreCase = true)) {
                "FCM-xTer-v$verName-android14-compat.apk"
            } else {
                "FCM-xTer-v$verName.apk"
            }
            if (targetUrl.isNotBlank()) {
                _otaUpdateState.value = OtaUpdateState.UpdateAvailable(
                    GitHubReleaseInfo(
                        tagName = "v$verName",
                        normalizedVersion = verName,
                        releaseName = "FCM xTer v$verName",
                        changelog = cfg.message,
                        apkName = expectedApkName,
                        apkDownloadUrl = targetUrl,
                        apkSizeBytes = 0L,
                        htmlUrl = targetUrl
                    )
                )
            }
        }
        _showUpdateDialog.value = true
        if (_otaUpdateState.value !is OtaUpdateState.Downloading &&
            _otaUpdateState.value !is OtaUpdateState.ReadyToInstall
        ) {
            checkForUpdates(isManual = true)
        }
    }

    fun downloadAndInstallUpdate() {
        val current = _otaUpdateState.value
        val release = when (current) {
            is OtaUpdateState.UpdateAvailable -> current.release
            is OtaUpdateState.Error -> return
            else -> return
        }
        val app = getApplication<Application>()
        viewModelScope.launch {
            _otaUpdateState.value = OtaUpdateState.Downloading(release, 0f, 0L, release.apkSizeBytes)
            val downloadResult = GitHubUpdateManager.downloadApk(
                context = app,
                release = release
            ) { progress, downloaded, total ->
                _otaUpdateState.value = OtaUpdateState.Downloading(
                    release = release,
                    progress = progress,
                    downloadedBytes = downloaded,
                    totalBytes = total
                )
            }
            downloadResult.onSuccess { apkFile ->
                _otaUpdateState.value = OtaUpdateState.ReadyToInstall(release, apkFile)
                _showUpdateDialog.value = true
            }.onFailure { err ->
                val msg = "${currentStrings().updateErrorPrefix}${err.localizedMessage ?: "Download error"}"
                _otaUpdateState.value = OtaUpdateState.Error(msg)
                _events.emit(msg)
            }
        }
    }

    fun installDownloadedApk(onLaunchedInstaller: () -> Unit = {}) {
        val state = _otaUpdateState.value
        if (state is OtaUpdateState.ReadyToInstall) {
            val app = getApplication<Application>()
            val launched = GitHubUpdateManager.launchApkInstaller(app, state.apkFile)
            if (launched) {
                onLaunchedInstaller()
            } else {
                viewModelScope.launch {
                    _events.emit(currentStrings().updatePermissionNote)
                }
            }
        }
    }
}
