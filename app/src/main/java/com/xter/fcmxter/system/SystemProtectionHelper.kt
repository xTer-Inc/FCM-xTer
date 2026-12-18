package com.xter.fcmxter.system

import android.Manifest
import android.app.AppOpsManager
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku
import java.net.InetSocketAddress
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val iconBitmap: ImageBitmap?,
    val isSystemApp: Boolean
)

data class GmsDiagnosticStatus(
    val gmsInstalled: Boolean,
    val gsfInstalled: Boolean,
    val locationProviderReady: Boolean,
    val findMyDeviceReady: Boolean,
    val gmsWhitelistedInMillet: Boolean,
    val totalWhitelistedCount: Int,
    val gmsPersistentWhitelisted: Boolean = false,
    val locationFusedWhitelisted: Boolean = false,
    val systemLocationEnabled: Boolean = true,
    val coreGmsMatchedCount: Int = 0,
    val coreGmsTotalCount: Int = 5,
    val appPackageWhitelisted: Boolean = false,
    val liveMilletString: String = ""
)

data class MilletWriteResult(
    val writeAttempted: Boolean,
    val writeSucceeded: Boolean,
    val writtenValue: String,
    val readBackValue: String,
    val coreGmsFoundCount: Int,
    val coreGmsTotalCount: Int,
    val appPackagePresent: Boolean,
    val allCoreVerified: Boolean,
    val totalPackagesCount: Int
)

data class DeviceProtectionSnapshot(
    val fcmZeroWhitelisted: Boolean,
    val milletContainsApp: Boolean,
    val fcmZeroAutostartGranted: Boolean,
    val autostartCheckSupported: Boolean,
    val selfMaintenanceGranted: Boolean,
    val writeSettingsGranted: Boolean,
    val batteryOptimizationIgnored: Boolean,
    val automaticProtectionEnabled: Boolean,
    val requiredGmsItemsReady: Boolean,
    val persistentNotificationActive: Boolean,
    val rawMilletNoRestrict: String,
    val coreGmsMatchedCount: Int = 0,
    val coreGmsTotalCount: Int = 5,
    val romProfile: RomProfile = RomProfile(
        romType = ChineseRomType.HYPEROS_MIUI,
        oemDisplayName = "Xiaomi HyperOS",
        romVersionLabel = "MILLET Engine",
        usesMilletTable = true
    )
) {
    val isBackgroundReady: Boolean
        get() = batteryOptimizationIgnored || if (romProfile.usesMilletTable) {
            fcmZeroAutostartGranted && milletContainsApp
        } else {
            persistentNotificationActive
        }

    val isOverallProtected: Boolean
        get() = if (romProfile.usesMilletTable) {
            writeSettingsGranted &&
                isBackgroundReady &&
                milletContainsApp &&
                requiredGmsItemsReady
        } else {
            writeSettingsGranted &&
                isBackgroundReady &&
                requiredGmsItemsReady
        }

    val needsFirstLaunchSetup: Boolean
        get() = !writeSettingsGranted || !batteryOptimizationIgnored
}

data class FcmWakeResult(
    val broadcastsSent: Int,
    val networkConnected: Boolean,
    val mtalkReachable: Boolean,
    val latencyMs: Long,
    val errorMessage: String? = null,
    val vpnPulseExecuted: Boolean = false,
    val externalVpnDetected: Boolean = false,
    val gmsServicesPoked: Int = 0,
    val shizukuExecuted: Boolean = false
)

enum class ReconnectPipelineStage {
    IDLE,
    STAGE_1_VPN_PULSE,
    STAGE_2_GMS_WAKE,
    STAGE_3_SHIZUKU_WAKE,
    PROBING_MTALK,
    COMPLETED
}

data class FcmReconnectLiveStatus(
    val isRunning: Boolean = false,
    val stage: ReconnectPipelineStage = ReconnectPipelineStage.IDLE,
    val currentStatusLine: String = "",
    val completedTrail: String = "",
    val vpnPrepared: Boolean = false,
    val vpnPulseExecuted: Boolean = false,
    val externalVpnActive: Boolean = false,
    val gmsServicesPoked: Int = 0,
    val shizukuRunning: Boolean = false,
    val shizukuGranted: Boolean = false,
    val shizukuExecuted: Boolean = false
)

    // Note: helper classes above; SystemProtectionHelper starts below
object SystemProtectionHelper {

    const val APP_PACKAGE = "com.xter.fcmxter"
    const val GMS_PACKAGE = "com.google.android.gms"
    const val GMS_PERSISTENT_PACKAGE = "com.google.android.gms.persistent"
    const val GMS_LOCATION_PACKAGE = "com.google.android.gms.location"
    const val VENDING_PACKAGE = "com.android.vending"
    const val GSF_PACKAGE = "com.google.android.gsf"
    const val ADM_PACKAGE = "com.google.android.apps.adm"
    const val LOCATION_PACKAGE = "com.google.android.location"
    const val FUSED_LOCATION_PACKAGE = "com.android.location.fused"
    const val XIAOMI_FUSED_LOCATION_PACKAGE = "com.xiaomi.location.fused"

    const val MILLET_KEY = "MILLET_NO_RESTRICT_APP"
    const val LEGACY_MILLET_KEY = "millet_no_restrict"
    const val POWER_SAVE_PRE_CLEAN_KEY = "POWER_SAVE_PRE_CLEAN_WHITE_LIST"
    const val BACKGROUND_APP_LIST_KEY = "background_app_list"

    const val MTALK_HOST = "mtalk.google.com"
    const val MTALK_PORT = 5228

    val FCM_HEARTBEAT_ACTIONS = listOf(
        "com.google.android.intent.action.GTALK_HEARTBEAT",
        "com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE",
        "com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE_STARTED",
        "com.google.android.gms.gcm.ACTION_CHECK_QUEUE",
        "com.google.android.c2dm.intent.REGISTER"
    )

    val CORE_GMS_LOCATION_PACKAGES = listOf(
        GMS_PACKAGE,
        GMS_PERSISTENT_PACKAGE,
        GSF_PACKAGE,
        LOCATION_PACKAGE,
        FUSED_LOCATION_PACKAGE
    )

    val MANDATORY_CORE_MILLET_PACKAGES = listOf(APP_PACKAGE) + CORE_GMS_LOCATION_PACKAGES

    val BASE_MILLET_PACKAGES = MANDATORY_CORE_MILLET_PACKAGES

    var isWritingMillet: Boolean
        get() = com.xter.fcmxter.setedit.SetEditSettingsHelper.isInternalWriteInProgress
        set(_) {}

    fun isXiaomiDevice(): Boolean {
        val manufacturer = Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT)
        val brand = Build.BRAND.orEmpty().lowercase(Locale.ROOT)
        return manufacturer.contains("xiaomi") ||
            manufacturer.contains("redmi") ||
            manufacturer.contains("poco") ||
            brand.contains("xiaomi") ||
            brand.contains("redmi") ||
            brand.contains("poco")
    }

    fun getFirstLaunchBatchPermissions(
        sdkInt: Int = Build.VERSION.SDK_INT,
        isXiaomi: Boolean = isXiaomiDevice()
    ): Array<String> {
        val list = mutableListOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU && !isXiaomi) {
            list.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return list.toTypedArray()
    }

    fun getStartupRuntimePermissions(): Array<String> = getFirstLaunchBatchPermissions()

    fun isLegacyWriteSettingsTarget(context: Context): Boolean =
        runCatching { context.applicationInfo.targetSdkVersion < Build.VERSION_CODES.M }
            .getOrDefault(false)

    fun hasWriteSettings(context: Context): Boolean =
        runCatching { Settings.System.canWrite(context) }.getOrDefault(false)

    fun hasWriteSecureSettings(context: Context): Boolean =
        runCatching {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_SECURE_SETTINGS
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    fun canSelfMaintainWhitelist(context: Context): Boolean =
        hasWriteSettings(context) || hasWriteSecureSettings(context)

    fun openHyperOsUnifiedPermissionEditor(context: Context): Boolean {
        val pm = context.packageManager
        val candidates = buildList {
            if (isXiaomiDevice()) {
                add(
                    Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                        setClassName(
                            "com.miui.securitycenter",
                            "com.miui.permcenter.permissions.PermissionsEditorActivity"
                        )
                        putExtra("extra_pkgname", context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                add(
                    Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                        putExtra("extra_pkgname", context.packageName)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
            add(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            add(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
        for (intent in candidates) {
            try {
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Throwable) {
                // Fall through safely to next candidate
            }
        }
        return false
    }

    fun openManageWriteSettings(context: Context): Boolean {
        val pm = context.packageManager
        val candidates = listOf(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        for (intent in candidates) {
            try {
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Throwable) {
            }
        }
        return false
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        return runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            pm.isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }

    fun requestIgnoreBatteryOptimizations(context: Context): Boolean {
        val pm = context.packageManager
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
                true
            } else {
                openAppDetailsSettings(context, context.packageName)
            }
        } catch (_: Throwable) {
            openAppDetailsSettings(context, context.packageName)
        }
    }

    fun isVietnamRegion(): Boolean = VietnamRegionDetector.isVietnamLocale()

    fun parseMilletPackages(raw: String?): List<String> =
        raw.orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            .distinct()

    fun buildMergedMilletWhitelist(
        existingRaw: String?,
        userSelectedPackages: Collection<String>,
        explicitlyUnchecked: Set<String> = emptySet()
    ): String {
        val merged = LinkedHashSet<String>()

        // 1. All currently checked user apps
        userSelectedPackages
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            .forEach { merged.add(it) }

        // 2. Existing non-empty entries already in MILLET_NO_RESTRICT_APP not explicitly unchecked
        parseMilletPackages(existingRaw)
            .filterNot { explicitlyUnchecked.contains(it) }
            .forEach { merged.add(it) }

        // 3. Mandatory Core App, GMS & Location Packages ALWAYS appended at the end
        MANDATORY_CORE_MILLET_PACKAGES.forEach { corePkg ->
            merged.remove(corePkg)
            merged.add(corePkg)
        }

        return merged.joinToString(",")
    }

    fun mergeMilletPackages(
        existingRaw: String?,
        packagesToAdd: Collection<String>
    ): String = buildMergedMilletWhitelist(
        existingRaw = existingRaw,
        userSelectedPackages = packagesToAdd
    )

    fun readMilletNoRestrict(context: Context): String {
        val cr = context.contentResolver
        val systemPrimary = runCatching { Settings.System.getString(cr, MILLET_KEY) }.getOrNull()
        if (!systemPrimary.isNullOrBlank() && !systemPrimary.equals("null", ignoreCase = true)) {
            return systemPrimary
        }
        val candidates = listOfNotNull(
            runCatching { Settings.Secure.getString(cr, MILLET_KEY) }.getOrNull(),
            runCatching { Settings.Global.getString(cr, MILLET_KEY) }.getOrNull(),
            runCatching { Settings.System.getString(cr, LEGACY_MILLET_KEY) }.getOrNull(),
            runCatching { Settings.Secure.getString(cr, LEGACY_MILLET_KEY) }.getOrNull(),
            runCatching { Settings.Global.getString(cr, LEGACY_MILLET_KEY) }.getOrNull()
        )
        return candidates.firstOrNull { !it.isNullOrBlank() && !it.equals("null", ignoreCase = true) } ?: ""
    }

    fun hasAllMandatoryCorePackages(context: Context): Boolean {
        val raw = runCatching { Settings.System.getString(context.contentResolver, MILLET_KEY) }.getOrNull()
        val entries = parseMilletPackages(raw).toSet()
        return MANDATORY_CORE_MILLET_PACKAGES.all { entries.contains(it) }
    }

    /**
     * Single-source-of-truth writer for Settings.System["MILLET_NO_RESTRICT_APP"].
     * Every write path (onCreate, onResume, user toggle, Protect Now, ContentObserver, Worker, Wake)
     * routes through this method, pauses ContentObserver self-triggers during the write,
     * and immediately reads back the stored value for 5/5 verification.
     */
    fun writeMilletWhitelist(
        context: Context,
        userSelectedPackages: Set<String>
    ): MilletWriteResult = com.xter.fcmxter.setedit.SetEditSettingsHelper.writeMilletWhitelist(
        context = context,
        userSelectedPackages = userSelectedPackages,
        explicitlyUnchecked = emptySet()
    )

    fun writeMilletWhitelist(
        context: Context,
        userSelectedPackages: Set<String>,
        explicitlyUnchecked: Set<String>
    ): MilletWriteResult = com.xter.fcmxter.setedit.SetEditSettingsHelper.writeMilletWhitelist(
        context = context,
        userSelectedPackages = userSelectedPackages,
        explicitlyUnchecked = explicitlyUnchecked
    )

    fun verifyMilletReadBack(
        writeAttempted: Boolean,
        writtenValue: String,
        readBackValue: String
    ): MilletWriteResult {
        val entries = parseMilletPackages(readBackValue).toSet()
        val coreGmsFound = CORE_GMS_LOCATION_PACKAGES.count { entries.contains(it) }
        val appPresent = entries.contains(APP_PACKAGE)
        val allVerified = appPresent && coreGmsFound == CORE_GMS_LOCATION_PACKAGES.size
        return MilletWriteResult(
            writeAttempted = writeAttempted,
            writeSucceeded = writeAttempted && allVerified,
            writtenValue = writtenValue,
            readBackValue = readBackValue,
            coreGmsFoundCount = coreGmsFound,
            coreGmsTotalCount = CORE_GMS_LOCATION_PACKAGES.size,
            appPackagePresent = appPresent,
            allCoreVerified = allVerified,
            totalPackagesCount = entries.size
        )
    }

    fun enforceMilletWhitelistLocally(context: Context, selectedPackages: Set<String>): Boolean {
        return writeMilletWhitelist(context, selectedPackages).allCoreVerified
    }

    private fun writeSecondaryHyperOsWhitelists(cr: android.content.ContentResolver, merged: String) {
        runCatching { Settings.System.putString(cr, POWER_SAVE_PRE_CLEAN_KEY, merged) }
        runCatching { Settings.System.putString(cr, BACKGROUND_APP_LIST_KEY, merged) }
    }

    fun togglePackageInMillet(
        context: Context,
        pkg: String,
        currentSelection: Set<String>
    ): Pair<Boolean, Set<String>> {
        if (PreferencesRepository.isAccessBlockedSync(context)) {
            return false to currentSelection
        }
        val currentMillet = parseMilletPackages(readMilletNoRestrict(context)).toSet()
        val wasChecked = currentSelection.contains(pkg) || currentMillet.contains(pkg)
        val nextSelection = if (wasChecked) {
            currentSelection - pkg
        } else {
            currentSelection + pkg
        }

        val unchecked = if (wasChecked) setOf(pkg) else emptySet()
        val result = writeMilletWhitelist(
            context = context,
            userSelectedPackages = nextSelection,
            explicitlyUnchecked = unchecked
        )
        return result.writeSucceeded to nextSelection
    }

    fun checkMiuiAutostart(context: Context): Pair<Boolean, Boolean> {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val method = appOps.javaClass.getMethod(
                "checkOpNoThrow",
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                String::class.java
            )
            val mode = method.invoke(appOps, 10008, Process.myUid(), context.packageName) as Int
            true to (mode == AppOpsManager.MODE_ALLOWED)
        }.getOrElse {
            false to false
        }
    }

    fun getProtectionSnapshot(
        context: Context,
        autoProtectionEnabled: Boolean,
        persistentNotificationActive: Boolean
    ): DeviceProtectionSnapshot {
        val romProfile = ChineseRomEngine.detectRomProfile()
        val usesMillet = romProfile.usesMilletTable
        val rawMillet = if (usesMillet) readMilletNoRestrict(context) else ""
        val entries = if (usesMillet) parseMilletPackages(rawMillet).toSet() else emptySet()
        val batteryIgnored = isBatteryOptimizationIgnored(context)
        val milletContainsApp = usesMillet && entries.contains(APP_PACKAGE)
        val fcmZeroWhitelisted = if (usesMillet) {
            milletContainsApp || batteryIgnored
        } else {
            batteryIgnored || persistentNotificationActive
        }
        val (autostartSupported, autostartGranted) = if (usesMillet) {
            checkMiuiAutostart(context)
        } else {
            false to false
        }
        val gmsStatus = checkGmsAndLocationStatus(context, romProfile, entries, rawMillet)
        val writeSettings = if (usesMillet) {
            hasWriteSettings(context) ||
                (isLegacyWriteSettingsTarget(context) && gmsStatus.gmsWhitelistedInMillet)
        } else {
            hasWriteSettings(context)
        }
        val selfMaint = writeSettings || hasWriteSecureSettings(context)

        return DeviceProtectionSnapshot(
            fcmZeroWhitelisted = fcmZeroWhitelisted,
            milletContainsApp = milletContainsApp,
            fcmZeroAutostartGranted = autostartGranted,
            autostartCheckSupported = autostartSupported,
            selfMaintenanceGranted = selfMaint,
            writeSettingsGranted = writeSettings,
            batteryOptimizationIgnored = batteryIgnored,
            automaticProtectionEnabled = autoProtectionEnabled,
            requiredGmsItemsReady = gmsStatus.gmsWhitelistedInMillet,
            persistentNotificationActive = persistentNotificationActive,
            rawMilletNoRestrict = rawMillet,
            coreGmsMatchedCount = gmsStatus.coreGmsMatchedCount,
            coreGmsTotalCount = gmsStatus.coreGmsTotalCount,
            romProfile = romProfile
        )
    }

    suspend fun getInstalledLaunchableApps(context: Context): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val seen = HashSet<String>()
            resolveInfos.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null
                val appInfo = info.activityInfo.applicationInfo
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val iconBitmap = runCatching { drawableToImageBitmap(info.loadIcon(pm)) }.getOrNull()
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    iconBitmap = iconBitmap,
                    isSystemApp = isSys
                )
            }.sortedWith(compareBy<InstalledAppInfo> { it.isSystemApp }.thenBy { it.label.lowercase(Locale.getDefault()) })
        }

    private fun drawableToImageBitmap(drawable: Drawable?): ImageBitmap? {
        if (drawable == null) return null
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap.asImageBitmap()
        }
        val size = 72
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap.asImageBitmap()
    }

    fun wakeFcmNow(context: Context): Int {
        if (PreferencesRepository.isAccessBlockedSync(context)) return 0
        var sentCount = 0
        val explicitTargets = listOf(GMS_PACKAGE, GSF_PACKAGE)
        val priorityActions = listOf(
            "com.google.android.intent.action.GTALK_HEARTBEAT",
            "com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE"
        )
        priorityActions.forEach { action ->
            explicitTargets.forEach { targetPkg ->
                try {
                    context.sendBroadcast(Intent(action).apply {
                        setPackage(targetPkg)
                        addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    })
                    sentCount++
                } catch (_: Throwable) {
                }
            }
        }
        FCM_HEARTBEAT_ACTIONS.forEach { action ->
            try {
                context.sendBroadcast(Intent(action).apply {
                    setPackage(GMS_PACKAGE)
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                })
                sentCount++
            } catch (_: Throwable) {
            }
            try {
                context.sendBroadcast(Intent(action).apply {
                    addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                })
            } catch (_: Throwable) {
            }
        }
        return sentCount
    }

    /**
     * Stage 2: Explicitly poke Google Play Services GCM/MCS service components via startService
     * and brief bindService attempts (safely wrapped for non-exported/restricted components).
     */
    suspend fun pokeGmsServices(context: Context): Int = withContext(Dispatchers.IO) {
        if (PreferencesRepository.isAccessBlockedSync(context)) return@withContext 0
        val gmsServiceComponents = listOf(
            ComponentName(GMS_PACKAGE, "com.google.android.gms.gcm.GcmService"),
            ComponentName(GMS_PACKAGE, "com.google.android.gms.gcm.McsService"),
            ComponentName(GMS_PACKAGE, "com.google.android.gms.gcm.http.GoogleHttpService")
        )
        var poked = 0
        gmsServiceComponents.forEach { comp ->
            val intent = Intent().apply { component = comp }
            val started = runCatching {
                context.startService(intent) != null
            }.getOrDefault(false)
            if (started) poked++

            val conn = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {}
                override fun onServiceDisconnected(name: ComponentName?) {}
            }
            val bound = runCatching {
                context.bindService(intent, conn, Context.BIND_AUTO_CREATE)
            }.getOrDefault(false)
            if (bound) {
                poked++
                delay(80L)
                runCatching { context.unbindService(conn) }
            }
        }
        poked
    }

    fun isShizukuRunning(): Boolean =
        runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false)

    fun isShizukuGranted(): Boolean =
        runCatching {
            isShizukuRunning() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

    fun requestShizukuPermissionIfRunning(requestCode: Int = 1002): Boolean {
        return runCatching {
            if (isShizukuRunning() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(requestCode)
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    /**
     * Stage 3: Execute privileged ROM-aware GMS/GSF Doze whitelist, AppOps background allow,
     * standby-bucket active boost, and heartbeat broadcast via Shizuku remote binder.
     */
    suspend fun wakeGmsViaShizuku(): Boolean = withContext(Dispatchers.IO) {
        if (!isShizukuGranted()) return@withContext false
        runCatching {
            val binder = Shizuku.getBinder() ?: return@runCatching false
            val service = IShizukuService.Stub.asInterface(binder) ?: return@runCatching false
            val romType = ChineseRomEngine.detectRomProfile().romType
            val script = ChineseRomEngine.buildPrivilegedShizukuWakeScript(romType)
            val cmd = arrayOf("sh", "-c", script)
            val process = service.newProcess(cmd, null, null) ?: return@runCatching false
            try {
                runCatching { process.waitForTimeout(3000L, "MILLISECONDS") }
                runCatching { process.inputStream?.close() }
                runCatching { process.errorStream?.close() }
                runCatching { process.outputStream?.close() }
            } finally {
                runCatching { process.destroy() }
            }
            true
        }.getOrDefault(false)
    }

    fun isExternalVpnActive(context: Context): Boolean =
        FcmNetworkPulseVpnService.isExternalVpnActive(context)

    suspend fun wakeFcmAndProbeMtalk(context: Context): FcmWakeResult = withContext(Dispatchers.IO) {
        if (PreferencesRepository.isAccessBlockedSync(context)) {
            return@withContext FcmWakeResult(
                broadcastsSent = 0,
                networkConnected = false,
                mtalkReachable = false,
                latencyMs = 0L,
                errorMessage = "Blocked"
            )
        }
        val externalVpn = isExternalVpnActive(context)
        val broadcastsSent = wakeFcmNow(context)
        val (networkConnected, mtalkReachable, latencyMs, errorMessage) = checkNetworkAndProbeMtalk(context)
        FcmWakeResult(
            broadcastsSent = broadcastsSent,
            networkConnected = networkConnected,
            mtalkReachable = mtalkReachable,
            latencyMs = latencyMs,
            errorMessage = errorMessage,
            externalVpnDetected = externalVpn
        )
    }

    suspend fun runAggressiveFcmReconnectPipeline(
        context: Context,
        selectedPackages: Set<String>,
        allowVpnPulse: Boolean,
        onStageUpdate: suspend (ReconnectPipelineStage) -> Unit = {}
    ): FcmWakeResult = withContext(Dispatchers.IO) {
        if (PreferencesRepository.isAccessBlockedSync(context)) {
            return@withContext FcmWakeResult(
                broadcastsSent = 0,
                networkConnected = false,
                mtalkReachable = false,
                latencyMs = 0L,
                errorMessage = "Blocked"
            )
        }
        val externalVpn = isExternalVpnActive(context)
        var vpnPulseExecuted = false
        if (allowVpnPulse && !externalVpn && FcmNetworkPulseVpnService.isPrepared(context)) {
            onStageUpdate(ReconnectPipelineStage.STAGE_1_VPN_PULSE)
            vpnPulseExecuted = FcmNetworkPulseVpnService.triggerPulse(context)
            delay(150L)
        }

        onStageUpdate(ReconnectPipelineStage.STAGE_2_GMS_WAKE)
        if (canSelfMaintainWhitelist(context)) {
            writeMilletWhitelist(context, selectedPackages)
        }
        val gmsPoked = pokeGmsServices(context)
        val broadcastsSent = wakeFcmNow(context)

        var shizukuExecuted = false
        if (isShizukuGranted()) {
            onStageUpdate(ReconnectPipelineStage.STAGE_3_SHIZUKU_WAKE)
            shizukuExecuted = wakeGmsViaShizuku()
        }

        onStageUpdate(ReconnectPipelineStage.PROBING_MTALK)
        val (networkConnected, mtalkReachable, latencyMs, errorMessage) = checkNetworkAndProbeMtalk(context)

        onStageUpdate(ReconnectPipelineStage.COMPLETED)
        FcmWakeResult(
            broadcastsSent = broadcastsSent,
            networkConnected = networkConnected,
            mtalkReachable = mtalkReachable,
            latencyMs = latencyMs,
            errorMessage = errorMessage,
            vpnPulseExecuted = vpnPulseExecuted,
            externalVpnDetected = externalVpn,
            gmsServicesPoked = gmsPoked,
            shizukuExecuted = shizukuExecuted
        )
    }

    private data class NetworkProbeTuple(
        val networkConnected: Boolean,
        val mtalkReachable: Boolean,
        val latencyMs: Long,
        val errorMessage: String?
    )

    private suspend fun checkNetworkAndProbeMtalk(context: Context): NetworkProbeTuple {
        var networkConnected = false
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm != null) {
                val activeNet = cm.activeNetwork
                val caps = activeNet?.let { cm.getNetworkCapabilities(it) }
                networkConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                runCatching { cm.reportNetworkConnectivity(activeNet, true) }

                if (!networkConnected) {
                    val netReady = CompletableDeferred<Boolean>()
                    val request = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    val callback = object : ConnectivityManager.NetworkCallback() {
                        override fun onAvailable(network: Network) {
                            netReady.complete(true)
                        }
                    }
                    runCatching { cm.requestNetwork(request, callback) }
                    networkConnected = withTimeoutOrNull(450L) { netReady.await() } ?: false
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        } catch (_: Throwable) {
        }

        var mtalkReachable = false
        var latencyMs = 0L
        var errorMessage: String? = null
        val startMs = System.currentTimeMillis()
        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            val rawSocket = factory.createSocket() as SSLSocket
            socket = rawSocket
            rawSocket.soTimeout = 1500
            rawSocket.connect(InetSocketAddress(MTALK_HOST, MTALK_PORT), 1500)
            rawSocket.startHandshake()
            latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            mtalkReachable = true
        } catch (t: Throwable) {
            latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            errorMessage = t.localizedMessage ?: t.javaClass.simpleName
        } finally {
            try {
                socket?.close()
            } catch (_: Throwable) {
            }
        }

        return NetworkProbeTuple(
            networkConnected = networkConnected,
            mtalkReachable = mtalkReachable,
            latencyMs = latencyMs,
            errorMessage = errorMessage
        )
    }

    fun isSystemLocationEnabled(context: Context): Boolean {
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return@runCatching false
            LocationManagerCompat.isLocationEnabled(lm)
        }.getOrDefault(true)
    }

    fun checkGmsAndLocationStatus(
        context: Context,
        romProfile: RomProfile = ChineseRomEngine.detectRomProfile(),
        parsedEntries: Set<String>? = null,
        rawMilletOverride: String? = null
    ): GmsDiagnosticStatus {
        val pm = context.packageManager
        val gmsInstalled = runCatching { pm.getPackageInfo(GMS_PACKAGE, 0) != null }.getOrDefault(false)
        val gsfInstalled = runCatching { pm.getPackageInfo(GSF_PACKAGE, 0) != null }.getOrDefault(false)
        val locationProviderReady = runCatching {
            pm.getPackageInfo(LOCATION_PACKAGE, 0) != null ||
                pm.getPackageInfo(FUSED_LOCATION_PACKAGE, 0) != null ||
                pm.getPackageInfo(XIAOMI_FUSED_LOCATION_PACKAGE, 0) != null ||
                gmsInstalled
        }.getOrDefault(gmsInstalled)
        val findMyDeviceReady = runCatching { pm.getPackageInfo(ADM_PACKAGE, 0) != null }.getOrDefault(false)
        val systemLocationEnabled = isSystemLocationEnabled(context)

        val usesMillet = romProfile.usesMilletTable
        val liveRaw = if (usesMillet) (rawMilletOverride ?: readMilletNoRestrict(context)) else ""
        val packages = if (usesMillet) {
            parsedEntries?.toList() ?: parseMilletPackages(liveRaw)
        } else {
            emptyList()
        }
        val packageSet = packages.toSet()
        val hasGmsPersistent = usesMillet && packageSet.contains(GMS_PERSISTENT_PACKAGE)
        val hasLocationFused = usesMillet &&
            packageSet.contains(FUSED_LOCATION_PACKAGE) &&
            packageSet.contains(LOCATION_PACKAGE)
        val coreGmsMatchedCount = if (usesMillet) {
            CORE_GMS_LOCATION_PACKAGES.count { packageSet.contains(it) }
        } else {
            0
        }
        val appPackageWhitelisted = usesMillet && packageSet.contains(APP_PACKAGE)
        val allFiveCorePresent = usesMillet && coreGmsMatchedCount == CORE_GMS_LOCATION_PACKAGES.size
        val gmsReadyForRom = if (usesMillet) {
            allFiveCorePresent
        } else {
            gmsInstalled && locationProviderReady
        }

        return GmsDiagnosticStatus(
            gmsInstalled = gmsInstalled,
            gsfInstalled = gsfInstalled,
            locationProviderReady = locationProviderReady,
            findMyDeviceReady = findMyDeviceReady,
            gmsWhitelistedInMillet = gmsReadyForRom,
            totalWhitelistedCount = packages.size,
            gmsPersistentWhitelisted = hasGmsPersistent,
            locationFusedWhitelisted = hasLocationFused,
            systemLocationEnabled = systemLocationEnabled,
            coreGmsMatchedCount = coreGmsMatchedCount,
            coreGmsTotalCount = CORE_GMS_LOCATION_PACKAGES.size,
            appPackageWhitelisted = appPackageWhitelisted,
            liveMilletString = liveRaw
        )
    }

    fun launchFcmDiagnostics(context: Context): Boolean {
        if (PreferencesRepository.isAccessBlockedSync(context)) return false
        // Fire heartbeats first safely
        wakeFcmNow(context)

        val candidates = listOf(
            Intent().apply {
                component = ComponentName(GMS_PACKAGE, "com.google.android.gms.gcm.GcmDiagnostics")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("android.settings.GCM_DIAGNOSTICS").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_VIEW, Uri.parse("https://fcm.googleapis.com")).apply {
                setPackage(GMS_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$GMS_PACKAGE")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
        val pm = context.packageManager
        for (intent in candidates) {
            try {
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Throwable) {
            }
        }
        return false
    }

    fun openGmsBatteryAndLocationSettings(context: Context): Boolean {
        val pm = context.packageManager
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$GMS_PACKAGE")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun openAppDetailsSettings(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$packageName")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            if (intent.resolveActivity(pm) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun openOemAutostartSettings(context: Context): Boolean {
        if (PreferencesRepository.isAccessBlockedSync(context)) return false
        val romType = ChineseRomEngine.detectRomProfile().romType
        return ChineseRomEngine.openOemAutostartSettings(context, romType)
    }

    fun openOemBackgroundPowerSettings(context: Context): Boolean {
        if (PreferencesRepository.isAccessBlockedSync(context)) return false
        val romType = ChineseRomEngine.detectRomProfile().romType
        return ChineseRomEngine.openOemBackgroundPowerSettings(context, romType)
    }

    fun openMiuiAutostartSettings(context: Context) {
        if (PreferencesRepository.isAccessBlockedSync(context)) return
        ChineseRomEngine.openOemAutostartSettings(context, ChineseRomEngine.detectRomProfile().romType)
    }
}
