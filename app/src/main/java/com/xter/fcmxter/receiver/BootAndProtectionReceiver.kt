package com.xter.fcmxter.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == Intent.ACTION_USER_PRESENT ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == FcmKeepAliveService.ACTION_RESTART_KEEPALIVE
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val appCtx = context.applicationContext
                    val prefs = PreferencesRepository(appCtx).preferencesFlow.first()
                    val readyForAutoMaintain = SystemProtectionHelper.isBatteryOptimizationIgnored(appCtx) &&
                        SystemProtectionHelper.hasWriteSettings(appCtx)
                    if (prefs.autoProtectionEnabled || readyForAutoMaintain) {
                        SystemProtectionHelper.enforceMilletWhitelistLocally(
                            appCtx,
                            prefs.selectedPackages
                        )
                        SystemProtectionHelper.wakeFcmAndProbeMtalk(appCtx)
                        if (action != Intent.ACTION_USER_PRESENT && action != FcmKeepAliveService.ACTION_RESTART_KEEPALIVE) {
                            ProtectionSyncWorker.schedule(appCtx)
                        }
                    }
                    val keepAliveEnabled = PreferencesRepository.isKeepAliveEnabledSync(appCtx) ||
                        prefs.persistentNotificationEnabled
                    if (keepAliveEnabled && (action != Intent.ACTION_USER_PRESENT || !FcmKeepAliveService.isRunning)) {
                        FcmKeepAliveService.start(appCtx)
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
