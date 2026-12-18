package com.xter.fcmxter.cloud

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.view.WindowManager
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.xter.fcmxter.system.ChineseRomEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Keep
@Immutable
data class DeviceHardwareSpecs(
    val deviceId: String = "",
    val manufacturer: String = Build.MANUFACTURER.orEmpty(),
    val brand: String = Build.BRAND.orEmpty(),
    val model: String = Build.MODEL.orEmpty(),
    val deviceCodeName: String = Build.DEVICE.orEmpty(),
    val deviceDisplayName: String = "",
    val deviceRegionModel: String = "",
    val romFullVersion: String = "",
    val androidVersion: String = Build.VERSION.RELEASE.orEmpty(),
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val securityPatch: String = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        Build.VERSION.SECURITY_PATCH.orEmpty()
    } else {
        ""
    },
    val buildId: String = Build.DISPLAY.orEmpty().ifBlank { Build.ID.orEmpty() },
    val kernelVersion: String = "",
    val soc: String = "",
    val cpuCores: Int = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
    val supportedAbis: String = Build.SUPPORTED_ABIS.joinToString(", "),
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val storageFreeGb: Double = 0.0,
    val storageTotalGb: Double = 0.0,
    val screenResolution: String = "",
    val screenDensityDpi: Int = 0,
    val refreshRateHz: Float = 60f,
    val supportedRefreshRates: String = "",
    val batteryPercent: Int = 0,
    val batteryCharging: Boolean = false,
    val batteryTempC: Double = 0.0,
    val batteryVoltageMv: Int = 0,
    val batteryTech: String = "",
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationAddress: String = "",
    val locationUpdatedAtMs: Long = 0L,
    val locationText: String = ""
)

object DeviceSpecsCollector {

    private const val PREFS_NAME = "fcm_xter_device_identity_prefs"
    private const val KEY_FALLBACK_DEVICE_ID = "fallback_device_uuid"
    private const val KNOWN_BAD_ANDROID_ID = "9774d56d682e549c"

    @SuppressLint("HardwareIds")
    fun getStableDeviceId(context: Context): String {
        val appContext = context.applicationContext
        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.trim()?.replace("/", "_").orEmpty()

        if (androidId.isNotBlank() &&
            !androidId.equals("unknown", ignoreCase = true) &&
            !androidId.equals(KNOWN_BAD_ANDROID_ID, ignoreCase = true)
        ) {
            return androidId
        }

        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_FALLBACK_DEVICE_ID, null)?.trim()
        if (!existing.isNullOrBlank()) {
            return existing
        }
        val generated = "dev_${UUID.randomUUID()}"
        prefs.edit().putString(KEY_FALLBACK_DEVICE_ID, generated).apply()
        return generated
    }

    suspend fun collect(context: Context): DeviceHardwareSpecs = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val deviceId = getStableDeviceId(appContext)
        val ram = collectRam(appContext)
        val storage = collectStorage()
        val display = collectDisplay(appContext)
        val battery = collectBattery(appContext)
        val romProfile = ChineseRomEngine.detectRomProfile()
        val (displayName, regionModel) = ChineseRomEngine.resolveDeviceDisplayAndRegion(appContext)
        val location = collectLocationSnapshot(appContext)

        DeviceHardwareSpecs(
            deviceId = deviceId,
            manufacturer = Build.MANUFACTURER.orEmpty().trim(),
            brand = Build.BRAND.orEmpty().trim(),
            model = Build.MODEL.orEmpty().trim(),
            deviceCodeName = Build.DEVICE.orEmpty().trim(),
            deviceDisplayName = displayName,
            deviceRegionModel = regionModel,
            romFullVersion = romProfile.romVersionLabel,
            androidVersion = Build.VERSION.RELEASE.orEmpty().trim(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH.orEmpty().trim()
            } else {
                ""
            },
            buildId = Build.DISPLAY.orEmpty().ifBlank { Build.ID.orEmpty() }.trim(),
            kernelVersion = collectKernelVersion(),
            soc = collectSocName(),
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            supportedAbis = Build.SUPPORTED_ABIS.joinToString(", "),
            ramUsedMb = ram.first,
            ramTotalMb = ram.second,
            storageFreeGb = storage.first,
            storageTotalGb = storage.second,
            screenResolution = display.resolution,
            screenDensityDpi = display.densityDpi,
            refreshRateHz = display.refreshRateHz,
            supportedRefreshRates = display.supportedRates,
            batteryPercent = battery.percent,
            batteryCharging = battery.isCharging,
            batteryTempC = battery.tempC,
            batteryVoltageMv = battery.voltageMv,
            batteryTech = battery.tech,
            locationLat = location.lat,
            locationLng = location.lng,
            locationAddress = location.address,
            locationUpdatedAtMs = location.updatedAtMs,
            locationText = location.displayText
        )
    }

    private fun collectRam(context: Context): Pair<Long, Long> {
        return runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching 0L to 0L
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val totalMb = mi.totalMem / (1024L * 1024L)
            val availMb = mi.availMem / (1024L * 1024L)
            val usedMb = (totalMb - availMb).coerceAtLeast(0L)
            usedMb to totalMb
        }.getOrDefault(0L to 0L)
    }

    private fun collectStorage(): Pair<Double, Double> {
        return runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val totalBytes = stat.totalBytes
            val freeBytes = stat.availableBytes
            val bytesPerGb = 1024.0 * 1024.0 * 1024.0
            val freeGb = ((freeBytes / bytesPerGb) * 100.0).roundToLong() / 100.0
            val totalGb = ((totalBytes / bytesPerGb) * 100.0).roundToLong() / 100.0
            freeGb to totalGb
        }.getOrDefault(0.0 to 0.0)
    }

    private data class DisplayInfo(
        val resolution: String,
        val densityDpi: Int,
        val refreshRateHz: Float,
        val supportedRates: String
    )

    @Suppress("DEPRECATION")
    private fun collectDisplay(context: Context): DisplayInfo {
        return runCatching {
            val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val defaultDisplay = dm?.getDisplay(Display.DEFAULT_DISPLAY)
            val resourcesDm = context.resources.displayMetrics
            val densityDpi = resourcesDm.densityDpi

            var widthPx = resourcesDm.widthPixels
            var heightPx = resourcesDm.heightPixels

            if (defaultDisplay != null) {
                val activeMode = defaultDisplay.mode
                if (activeMode != null && activeMode.physicalWidth > 0 && activeMode.physicalHeight > 0) {
                    widthPx = activeMode.physicalWidth
                    heightPx = activeMode.physicalHeight
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                val bounds = wm?.maximumWindowMetrics?.bounds
                if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
                    widthPx = bounds.width()
                    heightPx = bounds.height()
                }
            } else {
                val realMetrics = DisplayMetrics()
                val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                wm?.defaultDisplay?.getRealMetrics(realMetrics)
                if (realMetrics.widthPixels > 0 && realMetrics.heightPixels > 0) {
                    widthPx = realMetrics.widthPixels
                    heightPx = realMetrics.heightPixels
                }
            }

            val currentHz = defaultDisplay?.refreshRate ?: 60f
            val roundedCurrentHz = (currentHz * 10f).roundToInt() / 10f
            val supportedHzList = defaultDisplay?.supportedModes
                ?.map { "${it.refreshRate.roundToInt()}Hz" }
                ?.distinct()
                ?.sortedBy { it.removeSuffix("Hz").toIntOrNull() ?: 0 }
                .orEmpty()
                .ifEmpty { listOf("${currentHz.roundToInt()}Hz") }

            val shortSide = minOf(widthPx, heightPx)
            val longSide = maxOf(widthPx, heightPx)
            DisplayInfo(
                resolution = "${shortSide}x${longSide}",
                densityDpi = densityDpi,
                refreshRateHz = roundedCurrentHz,
                supportedRates = supportedHzList.joinToString(", ")
            )
        }.getOrDefault(
            DisplayInfo(
                resolution = "",
                densityDpi = context.resources.displayMetrics.densityDpi,
                refreshRateHz = 60f,
                supportedRates = "60Hz"
            )
        )
    }

    private data class BatteryInfo(
        val percent: Int,
        val isCharging: Boolean,
        val tempC: Double,
        val voltageMv: Int,
        val tech: String
    )

    private fun collectBattery(context: Context): BatteryInfo {
        return runCatching {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else 0
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            val tempC = (tempTenths / 10.0 * 10.0).roundToLong() / 10.0
            val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
            val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Li-ion" }
            BatteryInfo(pct, charging, tempC, voltageMv, tech)
        }.getOrDefault(BatteryInfo(0, false, 0.0, 0, "Li-ion"))
    }

    private fun collectKernelVersion(): String {
        val osVersion = System.getProperty("os.version").orEmpty().trim()
        val procLine = runCatching {
            File("/proc/version").takeIf { it.canRead() }?.readText()?.trim()
        }.getOrNull().orEmpty()
        return when {
            osVersion.isNotBlank() -> osVersion
            procLine.isNotBlank() -> procLine.lineSequence().firstOrNull().orEmpty().take(96)
            else -> Build.VERSION.INCREMENTAL.orEmpty()
        }
    }

    private val SOC_MARKETING_MAP: Map<String, String> = mapOf(
        "SM8750" to "Snapdragon 8 Elite",
        "SUN" to "Snapdragon 8 Elite",
        "SM8650" to "Snapdragon 8 Gen 3",
        "PINEAPPLE" to "Snapdragon 8 Gen 3",
        "SM8635" to "Snapdragon 8s Gen 3",
        "CLIFFS" to "Snapdragon 8s Gen 3",
        "SM8550" to "Snapdragon 8 Gen 2",
        "KALAMA" to "Snapdragon 8 Gen 2",
        "SM8475" to "Snapdragon 8+ Gen 1",
        "CAPE" to "Snapdragon 8+ Gen 1",
        "SM8450" to "Snapdragon 8 Gen 1",
        "TARO" to "Snapdragon 8 Gen 1",
        "SM7675" to "Snapdragon 7+ Gen 3",
        "SM7550" to "Snapdragon 7 Gen 3",
        "CROW" to "Snapdragon 7 Gen 3",
        "SM7475" to "Snapdragon 7+ Gen 2",
        "SM7435" to "Snapdragon 7s Gen 2",
        "PARROT" to "Snapdragon 6 Gen 1 / 7s Gen 2",
        "SM8350" to "Snapdragon 888",
        "SM8250" to "Snapdragon 865 / 870",
        "MT6991" to "Dimensity 9400",
        "MT6989" to "Dimensity 9300",
        "MT6985" to "Dimensity 9200",
        "MT6983" to "Dimensity 9000",
        "MT6897" to "Dimensity 8300",
        "MT6896" to "Dimensity 8200",
        "MT6895" to "Dimensity 8100",
        "MT6878" to "Dimensity 7300"
    )

    fun formatSocName(
        socVendor: String,
        socModel: String,
        boardProp: String,
        cpuInfoHw: String,
        hardwareFallback: String
    ): String {
        val rawCombined = listOf(socVendor.trim(), socModel.trim())
            .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
            .joinToString(" ")
            .ifBlank { boardProp.trim() }
            .ifBlank { cpuInfoHw.trim() }
            .ifBlank { hardwareFallback.trim() }

        val searchPool = listOf(socModel, boardProp, cpuInfoHw, rawCombined)
        for (candidate in searchPool) {
            val upper = candidate.trim().uppercase(Locale.ROOT)
            if (upper.isBlank()) continue
            val matchedEntry = SOC_MARKETING_MAP.entries.firstOrNull { (code, _) ->
                upper == code || upper.contains(code)
            }
            if (matchedEntry != null) {
                val rawTag = rawCombined.ifBlank { matchedEntry.key }
                return if (rawTag.contains(matchedEntry.value, ignoreCase = true)) {
                    rawTag
                } else {
                    "${matchedEntry.value} ($rawTag)"
                }
            }
        }
        return rawCombined
    }

    private fun collectSocName(): String {
        val socVendor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MANUFACTURER.orEmpty().trim()
        } else {
            ""
        }
        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.orEmpty().trim()
        } else {
            ""
        }
        val boardProp = getSystemPropertySafe("ro.board.platform")
            .ifBlank { getSystemPropertySafe("ro.hardware.chipname") }
            .ifBlank { getSystemPropertySafe("ro.mediatek.platform") }
        val cpuInfoHw = runCatching {
            File("/proc/cpuinfo").takeIf { it.canRead() }?.useLines { lines ->
                lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.trim()
            }
        }.getOrNull().orEmpty()
        val fallback = Build.HARDWARE.orEmpty().ifBlank { Build.BOARD.orEmpty() }
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }

        return formatSocName(
            socVendor = socVendor,
            socModel = socModel,
            boardProp = boardProp,
            cpuInfoHw = cpuInfoHw,
            hardwareFallback = fallback
        )
    }

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private data class LocationSnapshot(
        val lat: Double? = null,
        val lng: Double? = null,
        val address: String = "",
        val updatedAtMs: Long = 0L,
        val displayText: String = ""
    )

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private fun collectLocationSnapshot(context: Context): LocationSnapshot {
        if (!hasLocationPermission(context)) {
            return LocationSnapshot()
        }
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                ?: return@runCatching LocationSnapshot()

            val providers = listOfNotNull(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            )
            var bestLocation: Location? = null
            for (provider in providers) {
                val candidate = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
                if (bestLocation == null || candidate.time > bestLocation.time) {
                    bestLocation = candidate
                }
            }
            val loc = bestLocation ?: return@runCatching LocationSnapshot()

            val addressLine = runCatching {
                if (!Geocoder.isPresent()) return@runCatching ""
                val geocoder = Geocoder(context, Locale.getDefault())
                val results = geocoder.getFromLocation(loc.latitude, loc.longitude, 1)
                val addr = results?.firstOrNull() ?: return@runCatching ""
                listOfNotNull(
                    addr.subAdminArea?.takeIf { it.isNotBlank() },
                    addr.adminArea?.takeIf { it.isNotBlank() },
                    addr.countryName?.takeIf { it.isNotBlank() }
                ).distinct().joinToString(", ").ifBlank {
                    addr.getAddressLine(0).orEmpty()
                }
            }.getOrDefault("")

            val coords = String.format(Locale.US, "%.4f, %.4f", loc.latitude, loc.longitude)
            val display = if (addressLine.isNotBlank()) "$addressLine ($coords)" else coords
            LocationSnapshot(
                lat = loc.latitude,
                lng = loc.longitude,
                address = addressLine.ifBlank { coords },
                updatedAtMs = if (loc.time > 0L) loc.time else System.currentTimeMillis(),
                displayText = display
            )
        }.getOrDefault(LocationSnapshot())
    }

    private fun getSystemPropertySafe(key: String): String {
        return runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
    }
}
