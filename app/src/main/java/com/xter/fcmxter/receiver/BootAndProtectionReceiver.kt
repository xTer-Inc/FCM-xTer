package com.xter.fcmxter.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.service.FcmKeepAliveService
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
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            ProtectionFreezeManager.freezeAll(appCtx)
            return
        }
        if (action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == FcmKeepAliveService.ACTION_RESTART_KEEPALIVE
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                        ProtectionFreezeManager.freezeAll(appCtx)
                        return@launch
                    }
                    val prefs = PreferencesRepository(appCtx).preferencesFlow.first()
                    if (com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) {
                        try {
                            com.xter.fcmxter.setedit.SetEditSettingsHelper.writeMilletWhitelist(
                                appCtx,
                                prefs.selectedPackages
                            )
                        } catch (_: Throwable) {
                        }
                    }
                    val readyForAutoMaintain = SystemProtectionHelper.isBatteryOptimizationIgnored(appCtx) &&
                        SystemProtectionHelper.canSelfMaintainWhitelist(appCtx)
                    if (prefs.autoProtectionEnabled || readyForAutoMaintain) {
                        runCatching { SystemProtectionHelper.wakeFcmAndProbeMtalk(appCtx) }
                        if (action != FcmKeepAliveService.ACTION_RESTART_KEEPALIVE) {
                            runCatching { ProtectionSyncWorker.schedule(appCtx) }
                        }
                    }
                    val keepAliveEnabled = PreferencesRepository.isKeepAliveEnabledSync(appCtx) ||
                        prefs.persistentNotificationEnabled
                    if (keepAliveEnabled && !FcmKeepAliveService.isRunning) {
                        FcmKeepAliveService.start(appCtx)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
