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
                val overlayBarEnabled = PreferencesRepository.isCornerOverlayBarEnabledSync(appCtx)

                if (keepAliveEnabled) {
                    runCatching { WatchdogJobService.schedule(appCtx) }
                    if (!FcmKeepAliveService.isRunning) {
                        FcmKeepAliveService.start(appCtx)
                    }
                }
                if (keepAliveEnabled || overlayBarEnabled) {
                    runCatching { com.xter.fcmxter.service.FcmGuardJobService.schedule(appCtx) }
                    if (!com.xter.fcmxter.service.FcmGuardService.isRunning) {
                        com.xter.fcmxter.service.FcmGuardService.start(appCtx)
                    }
                }
                if (overlayBarEnabled &&
                    com.xter.fcmxter.system.GeminiAssistantController.hasOverlayPermission(appCtx) &&
                    !com.xter.fcmxter.service.GeminiOverlayBarService.isRunning
                ) {
                    com.xter.fcmxter.service.GeminiOverlayBarService.start(appCtx)
                }

                // Post-reboot / post-update Gemini screen context health check (read-only)
                if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    val health = com.xter.fcmxter.system.GeminiAssistantController
                        .checkGeminiScreenContextHealth(appCtx)
                    if (!health.isActive) {
                        com.xter.fcmxter.notification.LocalAlertNotifier.notifyGeminiContextReset(appCtx)
                    }
                    runCatching {
                        com.xter.fcmxter.calendar.PersonalEventsRepository.rescheduleAllReminders(appCtx)
                    }
                    runCatching {
                        val interval = com.xter.fcmxter.weather.WeatherRepository.loadConfig(appCtx).refreshIntervalMinutes
                        com.xter.fcmxter.weather.WeatherRefreshWorker.schedule(appCtx, interval)
                        com.xter.fcmxter.widget.xTerWeatherWidgetProvider.updateAllWidgets(appCtx)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}
