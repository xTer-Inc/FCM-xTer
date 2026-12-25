package com.xter.fcmxter.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.service.WatchdogJobService
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.worker.ProtectionSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootAndProtectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appCtx = context.applicationContext ?: context
        val isSupportedAction = action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == FcmKeepAliveService.ACTION_RESTART_KEEPALIVE
        if (!isSupportedAction) return

        // Handle Direct Boot safely before first unlock (credential-encrypted storage unavailable)
        if (!WatchdogJobService.isUserUnlocked(appCtx)) {
            if (PreferencesRepository.isAccessBlockedDirectBootSafe(appCtx)) {
                return
            }
            val dpKeepAlive = PreferencesRepository.isKeepAliveEnabledDirectBootSafe(appCtx)
            if (dpKeepAlive) {
                runCatching { WatchdogJobService.schedule(appCtx) }
                if (!FcmKeepAliveService.isRunning) {
                    runCatching { FcmKeepAliveService.start(appCtx) }
                }
            }
            return
        }

        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            ProtectionFreezeManager.freezeAll(appCtx)
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                    ProtectionFreezeManager.freezeAll(appCtx)
                    return@launch
                }
                val prefs = runCatching {
                    PreferencesRepository(appCtx).preferencesFlow.first()
                }.getOrNull()

                if (com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) {
                    try {
                        com.xter.fcmxter.setedit.SetEditSettingsHelper.writeMilletWhitelist(
                            appCtx,
                            prefs?.selectedPackages ?: emptySet()
                        )
                    } catch (_: Throwable) {
                    }
                }

                val readyForAutoMaintain = SystemProtectionHelper.isBatteryOptimizationIgnored(appCtx) &&
                    SystemProtectionHelper.canSelfMaintainWhitelist(appCtx)
                if (prefs?.autoProtectionEnabled == true || readyForAutoMaintain) {
                    runCatching { SystemProtectionHelper.wakeFcmAndProbeMtalk(appCtx) }
                    if (action != FcmKeepAliveService.ACTION_RESTART_KEEPALIVE) {
                        runCatching { ProtectionSyncWorker.schedule(appCtx) }
                    }
                }

                val keepAliveEnabled = PreferencesRepository.isKeepAliveEnabledSync(appCtx) ||
                    (prefs?.persistentNotificationEnabled == true)
                val shieldEnabled = PreferencesRepository.isUsbDebugShieldEnabledSync(appCtx) ||
                    PreferencesRepository.isForceDarkPerAppEnabledSync(appCtx)
                val assistantRebindEnabled = PreferencesRepository.isAssistantAutoRebindEnabledSync(appCtx)
                val overlayBarEnabled = PreferencesRepository.isCornerOverlayBarEnabledSync(appCtx)
                val powerButtonEnabled = PreferencesRepository.isPowerButtonGeminiEnabledSync(appCtx)

                if (keepAliveEnabled) {
                    runCatching { WatchdogJobService.schedule(appCtx) }
                    if (!FcmKeepAliveService.isRunning) {
                        FcmKeepAliveService.start(appCtx)
                    }
                }
                if (keepAliveEnabled || shieldEnabled || assistantRebindEnabled || overlayBarEnabled || powerButtonEnabled) {
                    runCatching { com.xter.fcmxter.service.FcmGuardJobService.schedule(appCtx) }
                    if (!com.xter.fcmxter.service.FcmGuardService.isRunning) {
                        com.xter.fcmxter.service.FcmGuardService.start(appCtx)
                    }
                }
                if (shieldEnabled && !com.xter.fcmxter.service.AppHideWatchService.isRunning) {
                    com.xter.fcmxter.service.AppHideWatchService.start(appCtx)
                }
                if (assistantRebindEnabled) {
                    runCatching {
                        com.xter.fcmxter.service.AssistantRebindJobService.scheduleImmediate(appCtx, 5_000L)
                    }
                }
                if (overlayBarEnabled &&
                    com.xter.fcmxter.system.ShizukuShellHelper.hasOverlayPermission(appCtx) &&
                    !com.xter.fcmxter.service.GeminiOverlayBarService.isRunning
                ) {
                    com.xter.fcmxter.service.GeminiOverlayBarService.start(appCtx)
                }
                if (powerButtonEnabled &&
                    com.xter.fcmxter.system.ShizukuShellHelper.hasReadLogsPermission(appCtx) &&
                    !com.xter.fcmxter.service.GeminiEventLogService.isRunning
                ) {
                    com.xter.fcmxter.service.GeminiEventLogService.start(appCtx)
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}
