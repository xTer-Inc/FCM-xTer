package com.xter.fcmxter.system

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.xter.fcmxter.data.PreferencesRepository

/**
 * Optional, strictly reversible USB Debug / Developer Options shield.
 * When a user-selected sensitive app (e.g., banking/eID) enters the foreground,
 * temporarily sets adb_enabled=0 and development_settings_enabled=0, then restores
 * the exact previous values as soon as the user returns to another app or home screen.
 */
object UsbDebugShieldManager {

    private val IGNORED_TRANSIENT_PACKAGES = setOf(
        "android",
        "com.android.systemui"
    )

    fun hasUsageStatsPermission(context: Context): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return@runCatching false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return SystemProtectionHelper.hasWriteSecureSettings(context)
    }

    fun canControlDebugSettings(context: Context): Boolean {
        return hasWriteSecureSettings(context) || SystemProtectionHelper.isShizukuGranted()
    }

    fun openUsageAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun getForegroundPackageName(context: Context): String? {
        if (!hasUsageStatsPermission(context)) return null
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@runCatching null
            val now = System.currentTimeMillis()
            val events = usm.queryEvents(now - 12_000L, now)
            val event = UsageEvents.Event()
            var latestPkg: String? = null
            var latestTs = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isResume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isResume && event.timeStamp >= latestTs && !event.packageName.isNullOrBlank()) {
                    latestTs = event.timeStamp
                    latestPkg = event.packageName
                }
            }
            if (!latestPkg.isNullOrBlank()) return@runCatching latestPkg

            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000L, now)
            stats?.maxByOrNull { it.lastTimeUsed }?.packageName
        }.getOrNull()
    }

    fun checkAndApplyOnce(context: Context) {
        val appCtx = context.applicationContext ?: context
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            restoreIfShielded(appCtx)
            return
        }
        val shieldEnabled = PreferencesRepository.isUsbDebugShieldEnabledSync(appCtx)
        val forceDarkEnabled = PreferencesRepository.isForceDarkPerAppEnabledSync(appCtx)
        if (!shieldEnabled && !forceDarkEnabled) {
            restoreIfShielded(appCtx)
            return
        }
        val sensitivePackages = PreferencesRepository.getUsbDebugShieldPackagesSync(appCtx)
        if (sensitivePackages.isEmpty()) {
            restoreIfShielded(appCtx)
            return
        }
        val foregroundPkg = getForegroundPackageName(appCtx) ?: return
        if (foregroundPkg in IGNORED_TRANSIENT_PACKAGES) return

        val isTargetApp = foregroundPkg in sensitivePackages

        // 1. Reversible USB Debug & Developer Options shield
        val currentlyShielded = PreferencesRepository.isUsbDebugCurrentlyShieldedSync(appCtx)
        if (shieldEnabled && isTargetApp) {
            if (!currentlyShielded) {
                val prevAdb = readGlobalInt(appCtx, Settings.Global.ADB_ENABLED, 0)
                val prevDev = readGlobalInt(appCtx, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0)
                if (prevAdb != 0 || prevDev != 0) {
                    val hidAdb = if (prevAdb != 0) writeGlobalInt(appCtx, Settings.Global.ADB_ENABLED, 0) else true
                    val hidDev = if (prevDev != 0) writeGlobalInt(appCtx, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) else true
                    if (hidAdb || hidDev) {
                        PreferencesRepository.saveUsbDebugShieldSnapshotSync(
                            context = appCtx,
                            isShielded = true,
                            savedAdb = prevAdb,
                            savedDev = prevDev
                        )
                    }
                }
            }
        } else if (currentlyShielded) {
            restoreUsbDebugOnly(appCtx)
        }

        // 2. Reversible per-app Force Dark tracking
        val forceDarkActive = PreferencesRepository.isForceDarkActiveSync(appCtx)
        if (forceDarkEnabled && isTargetApp) {
            if (!forceDarkActive) {
                val prevProp = ShizukuShellHelper.exec("getprop debug.hwui.force_dark")?.output.orEmpty()
                val ok = ShizukuShellHelper.exec("setprop debug.hwui.force_dark true")?.isSuccess == true
                if (ok) {
                    PreferencesRepository.saveForceDarkSnapshotSync(appCtx, true, prevProp)
                }
            }
        } else if (forceDarkActive) {
            restoreForceDarkOnly(appCtx)
        }
    }

    fun restoreIfShielded(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        val okDebug = restoreUsbDebugOnly(appCtx)
        val okDark = restoreForceDarkOnly(appCtx)
        return okDebug && okDark
    }

    private fun restoreUsbDebugOnly(appCtx: Context): Boolean {
        if (!PreferencesRepository.isUsbDebugCurrentlyShieldedSync(appCtx)) return true
        val savedAdb = PreferencesRepository.getSavedAdbEnabledSync(appCtx)
        val savedDev = PreferencesRepository.getSavedDevSettingsEnabledSync(appCtx)
        val okDev = if (savedDev != 0) {
            writeGlobalInt(appCtx, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, savedDev)
        } else {
            true
        }
        val okAdb = if (savedAdb != 0) {
            writeGlobalInt(appCtx, Settings.Global.ADB_ENABLED, savedAdb)
        } else {
            true
        }
        if (okAdb && okDev) {
            PreferencesRepository.clearUsbDebugShieldSnapshotSync(appCtx)
        }
        return okAdb && okDev
    }

    private fun restoreForceDarkOnly(appCtx: Context): Boolean {
        if (!PreferencesRepository.isForceDarkActiveSync(appCtx)) return true
        val saved = PreferencesRepository.getSavedForceDarkValueSync(appCtx).ifBlank { "false" }
        val ok = ShizukuShellHelper.exec("setprop debug.hwui.force_dark $saved")?.isSuccess == true
        if (ok) {
            PreferencesRepository.saveForceDarkSnapshotSync(appCtx, false, "")
        }
        return ok
    }

    private fun readGlobalInt(context: Context, key: String, defaultValue: Int): Int {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, key, defaultValue)
        }.getOrDefault(defaultValue)
    }

    private fun writeGlobalInt(context: Context, key: String, value: Int): Boolean {
        if (hasWriteSecureSettings(context)) {
            val directOk = runCatching {
                Settings.Global.putInt(context.contentResolver, key, value)
            }.getOrDefault(false)
            if (directOk) return true
        }
        return ShizukuShellHelper.putSetting(context, "global", key, value.toString())
    }
}
