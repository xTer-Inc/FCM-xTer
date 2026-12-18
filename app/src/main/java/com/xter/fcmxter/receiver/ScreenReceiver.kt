package com.xter.fcmxter.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.setedit.SetEditSettingsHelper
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.worker.ProtectionSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ScreenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_USER_PRESENT && action != Intent.ACTION_BOOT_COMPLETED) {
            return
        }
        val appCtx = context.applicationContext ?: context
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
                val selected = prefs?.selectedPackages ?: emptySet()

                if (com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) {
                    try {
                        SetEditSettingsHelper.writeMilletWhitelist(
                            context = appCtx,
                            userSelectedPackages = selected
                        )
                    } catch (_: Throwable) {
                    }
                }

                if (action == Intent.ACTION_BOOT_COMPLETED) {
                    runCatching {
                        SystemProtectionHelper.wakeFcmAndProbeMtalk(appCtx)
                    }
                    if (prefs?.autoProtectionEnabled == true) {
                        runCatching {
                            ProtectionSyncWorker.schedule(appCtx)
                        }
                    }
                }

                val keepAliveEnabled = runCatching {
                    PreferencesRepository.isKeepAliveEnabledSync(appCtx) ||
                        (prefs?.persistentNotificationEnabled == true)
                }.getOrDefault(false)

                if (keepAliveEnabled && !FcmKeepAliveService.isRunning) {
                    runCatching {
                        FcmKeepAliveService.start(appCtx)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }
}
