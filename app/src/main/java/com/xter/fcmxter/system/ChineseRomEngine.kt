package com.xter.fcmxter.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

enum class ChineseRomType {
    HYPEROS_MIUI,
    ORIGINOS_FUNTOUCH,
    COLOROS_REALME,
    GENERIC_ANDROID
}

data class RomProfile(
    val romType: ChineseRomType,
    val oemDisplayName: String,
    val romVersionLabel: String,
    val usesMilletTable: Boolean
)

object ChineseRomEngine {

    private val OPLUS_BRANDS = setOf("oppo", "realme", "oneplus")
    private val VIVO_BRANDS = setOf("vivo", "iqoo")
    private val XIAOMI_BRANDS = setOf("xiaomi", "redmi", "poco")

    fun getSystemProperty(key: String): String {
        return runCatching {
            val spClass = Class.forName("android.os.SystemProperties")
            val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
            (getMethod.invoke(null, key, "") as? String).orEmpty().trim()
        }.getOrDefault("")
    }

    fun detectRomProfile(): RomProfile {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val brand = Build.BRAND.orEmpty()
        val miuiVer = getSystemProperty("ro.miui.ui.version.name")
        val miOsVer = getSystemProperty("ro.mi.os.version.name")
        val miOsInc = getSystemProperty("ro.mi.os.version.incremental")
        val buildInc = getSystemProperty("ro.build.version.incremental")
        val vivoVer = getSystemProperty("ro.vivo.os.version")
        val vivoDisplay = getSystemProperty("ro.vivo.os.build.display.id")
        val oplusVer = getSystemProperty("ro.build.version.oplusrom")
        val oppoVer = getSystemProperty("ro.build.version.opporom")
        val realmeVer = getSystemProperty("ro.build.version.realmeui")
        val displayId = getSystemProperty("ro.build.display.id").ifBlank { Build.DISPLAY.orEmpty() }

        return classifyRom(
            manufacturer = manufacturer,
            brand = brand,
            miuiProp = miuiVer,
            miOsProp = miOsVer,
            miOsIncrementalProp = miOsInc,
            buildIncrementalProp = buildInc,
            vivoProp = vivoVer,
            vivoDisplayProp = vivoDisplay,
            oplusProp = oplusVer.ifBlank { oppoVer },
            realmeProp = realmeVer,
            buildDisplayProp = displayId
        )
    }

    fun formatHyperOsVersion(
        miOsProp: String = "",
        miOsIncrementalProp: String = "",
        miuiProp: String = "",
        buildIncrementalProp: String = ""
    ): String {
        val versionRegex = Regex("""(?:OS|V816\.)?(\d+(?:\.\d+){1,3})""", RegexOption.IGNORE_CASE)
        val candidates = listOf(miOsIncrementalProp, buildIncrementalProp, miOsProp, miuiProp)
        for (raw in candidates) {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) continue
            val isHyperCandidate = trimmed.startsWith("OS", ignoreCase = true) ||
                trimmed.startsWith("V816", ignoreCase = true) ||
                miOsProp.isNotBlank() ||
                miOsIncrementalProp.isNotBlank()
            if (!isHyperCandidate) continue
            val match = versionRegex.find(trimmed)
            if (match != null) {
                val digits = match.groupValues[1]
                // Prefer dotted multi-segment version like 4.0.5.0 over short OS2.0 if deeper match exists later
                if (digits.count { it == '.' } >= 2 || candidates.none { c ->
                        val m = versionRegex.find(c.trim())
                        m != null && m.groupValues[1].count { ch -> ch == '.' } >= 2
                    }
                ) {
                    return "HyperOS $digits"
                }
            }
        }
        return miOsProp.ifBlank { miuiProp }.ifBlank { "MILLET Engine" }
    }

    fun classifyRom(
        manufacturer: String,
        brand: String,
        miuiProp: String = "",
        miOsProp: String = "",
        miOsIncrementalProp: String = "",
        buildIncrementalProp: String = "",
        vivoProp: String = "",
        vivoDisplayProp: String = "",
        oplusProp: String = "",
        realmeProp: String = "",
        buildDisplayProp: String = ""
    ): RomProfile {
        val mfg = manufacturer.lowercase(Locale.ROOT)
        val br = brand.lowercase(Locale.ROOT)

        if (XIAOMI_BRANDS.any { mfg.contains(it) || br.contains(it) } ||
            miuiProp.isNotBlank() ||
            miOsProp.isNotBlank() ||
            miOsIncrementalProp.isNotBlank()
        ) {
            val isHyperOs = miOsProp.isNotBlank() ||
                miOsIncrementalProp.isNotBlank() ||
                miuiProp.startsWith("V816", ignoreCase = true) ||
                miuiProp.startsWith("OS", ignoreCase = true) ||
                buildIncrementalProp.startsWith("OS", ignoreCase = true)
            val display = if (isHyperOs) "Xiaomi HyperOS" else "Xiaomi MIUI"
            val ver = if (isHyperOs) {
                formatHyperOsVersion(
                    miOsProp = miOsProp,
                    miOsIncrementalProp = miOsIncrementalProp,
                    miuiProp = miuiProp,
                    buildIncrementalProp = buildIncrementalProp
                )
            } else {
                miuiProp.ifBlank { buildIncrementalProp }.ifBlank { "MILLET Engine" }
            }
            return RomProfile(
                romType = ChineseRomType.HYPEROS_MIUI,
                oemDisplayName = display,
                romVersionLabel = ver,
                usesMilletTable = true
            )
        }

        if (VIVO_BRANDS.any { mfg.contains(it) || br.contains(it) } ||
            vivoProp.isNotBlank() ||
            vivoDisplayProp.isNotBlank()
        ) {
            val rawVivo = vivoProp.ifBlank { vivoDisplayProp }
            val isOrigin = rawVivo.contains("origin", ignoreCase = true) ||
                (rawVivo.takeWhile { it.isDigit() || it == '.' }.toDoubleOrNull()?.let { it >= 3.0 } == true)
            val display = when {
                br.contains("iqoo") || mfg.contains("iqoo") -> "iQOO OriginOS"
                isOrigin -> "Vivo OriginOS"
                else -> "Vivo / iQOO OriginOS"
            }
            val fullVer = when {
                vivoDisplayProp.isNotBlank() && vivoProp.isNotBlank() && !vivoDisplayProp.contains(vivoProp) ->
                    "$vivoProp ($vivoDisplayProp)"
                vivoDisplayProp.isNotBlank() -> vivoDisplayProp
                vivoProp.isNotBlank() -> vivoProp
                buildDisplayProp.isNotBlank() -> buildDisplayProp
                else -> "PEM Engine"
            }
            return RomProfile(
                romType = ChineseRomType.ORIGINOS_FUNTOUCH,
                oemDisplayName = display,
                romVersionLabel = fullVer,
                usesMilletTable = false
            )
        }

        if (OPLUS_BRANDS.any { mfg.contains(it) || br.contains(it) } ||
            oplusProp.isNotBlank() ||
            realmeProp.isNotBlank()
        ) {
            val display = when {
                br.contains("realme") || mfg.contains("realme") || realmeProp.isNotBlank() -> "Realme UI"
                br.contains("oneplus") || mfg.contains("oneplus") -> "OnePlus ColorOS / OxygenOS"
                else -> "OPPO ColorOS"
            }
            val baseVer = realmeProp.ifBlank { oplusProp }
            val ver = when {
                baseVer.isNotBlank() && buildDisplayProp.isNotBlank() && !buildDisplayProp.contains(baseVer) ->
                    "$baseVer ($buildDisplayProp)"
                baseVer.isNotBlank() -> baseVer
                buildDisplayProp.isNotBlank() -> buildDisplayProp
                else -> "Athena / Hans"
            }
            return RomProfile(
                romType = ChineseRomType.COLOROS_REALME,
                oemDisplayName = display,
                romVersionLabel = ver,
                usesMilletTable = false
            )
        }

        return RomProfile(
            romType = ChineseRomType.GENERIC_ANDROID,
            oemDisplayName = manufacturer.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
            }.ifBlank { "Android" },
            romVersionLabel = "Android ${Build.VERSION.RELEASE ?: ""}".trim()
                .let { base -> if (buildDisplayProp.isNotBlank()) "$base ($buildDisplayProp)" else base },
            usesMilletTable = false
        )
    }

    fun resolveDeviceDisplayAndRegion(
        context: Context? = null,
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        brand: String = Build.BRAND.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
        codeName: String = Build.DEVICE.orEmpty(),
        modDeviceProp: String = getSystemProperty("ro.product.mod_device"),
        miuiRegionProp: String = getSystemProperty("ro.miui.region"),
        hwcProp: String = getSystemProperty("ro.boot.hwc"),
        buildIncrementalProp: String = getSystemProperty("ro.mi.os.version.incremental")
            .ifBlank { getSystemProperty("ro.build.version.incremental") },
        vivoOverseasProp: String = getSystemProperty("ro.vivo.product.overseas"),
        oplusRegionProp: String = getSystemProperty("ro.oplus.regionmark")
            .ifBlank { getSystemProperty("ro.vendor.oplus.regionmark") },
        marketNameProp: String = getSystemProperty("ro.product.marketname")
            .ifBlank { getSystemProperty("ro.product.vendor.marketname") }
    ): Pair<String, String> {
        val normModel = model.trim().uppercase(Locale.ROOT)
        val friendlyBase = DeviceModelMapper.formatDisplayName(
            manufacturer = manufacturer,
            brand = brand,
            model = model,
            codeName = codeName,
            marketNameProp = marketNameProp
        )

        val modLower = modDeviceProp.trim().lowercase(Locale.ROOT)
        val incUpper = buildIncrementalProp.trim().uppercase(Locale.ROOT)
        val hwcUpper = hwcProp.trim().uppercase(Locale.ROOT)
        val miuiRegionUpper = miuiRegionProp.trim().uppercase(Locale.ROOT)
        val oplusUpper = oplusRegionProp.trim().uppercase(Locale.ROOT)

        val hasGlobalTag = modLower.contains("_global") ||
            modLower.contains("_eea") ||
            modLower.contains("_in") ||
            modLower.contains("_ru") ||
            modLower.contains("_tw") ||
            modLower.contains("_id") ||
            incUpper.contains("MIXM") ||
            incUpper.contains("EUXM") ||
            incUpper.contains("INXM") ||
            incUpper.contains("RUXM") ||
            incUpper.contains("TWXM") ||
            incUpper.contains("IDXM") ||
            hwcUpper in setOf("GLOBAL", "GL", "EEA", "IN", "RU") ||
            vivoOverseasProp.equals("yes", ignoreCase = true) ||
            vivoOverseasProp == "1" ||
            oplusUpper in setOf("EX", "EU", "IN", "TW", "GLOBAL")

        val hasChinaTag = hwcUpper == "CN" ||
            incUpper.contains("CNXM") ||
            miuiRegionUpper == "CN" ||
            vivoOverseasProp.equals("no", ignoreCase = true) ||
            vivoOverseasProp == "0" ||
            oplusUpper == "CN" ||
            (normModel.length >= 8 && normModel.endsWith("C") && !hasGlobalTag)

        val hasPlayStore = context?.let { ctx ->
            runCatching {
                ctx.packageManager.getPackageInfo("com.android.vending", 0)
                true
            }.getOrDefault(false)
        } ?: true

        val regionLabel = when {
            hasGlobalTag -> "Global"
            hasChinaTag -> "China"
            normModel.length >= 8 && normModel.endsWith("G") -> "Global"
            !hasPlayStore -> "China"
            else -> "Global"
        }

        val regionModel = DeviceModelMapper.formatWithRegion(friendlyBase, regionLabel)
        return friendlyBase to regionModel
    }

    /**
     * Builds the privileged Shizuku shell command tailored to the active Chinese ROM.
     */
    fun buildPrivilegedShizukuWakeScript(romType: ChineseRomType): String {
        val commonCommands = listOf(
            "am broadcast --user 0 -a com.google.android.intent.action.GTALK_HEARTBEAT",
            "am broadcast --user 0 -a com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE",
            "cmd deviceidle whitelist +com.google.android.gms",
            "cmd deviceidle whitelist +com.google.android.gsf",
            "appops set com.google.android.gms RUN_IN_BACKGROUND allow",
            "appops set com.google.android.gms RUN_ANY_IN_BACKGROUND allow",
            "am set-standby-bucket com.google.android.gms active"
        )
        val romSpecific = when (romType) {
            ChineseRomType.HYPEROS_MIUI -> listOf(
                "cmd deviceidle whitelist +com.xiaomi.location.fused",
                "appops set com.xter.fcmxter RUN_ANY_IN_BACKGROUND allow"
            )
            ChineseRomType.ORIGINOS_FUNTOUCH -> listOf(
                "am set-standby-bucket com.google.android.gsf active",
                "appops set com.xter.fcmxter RUN_ANY_IN_BACKGROUND allow"
            )
            ChineseRomType.COLOROS_REALME -> listOf(
                "am set-standby-bucket com.google.android.gsf active",
                "appops set com.xter.fcmxter RUN_ANY_IN_BACKGROUND allow"
            )
            ChineseRomType.GENERIC_ANDROID -> emptyList()
        }
        return (commonCommands + romSpecific).joinToString(" ; ")
    }

    fun openOemBackgroundPowerSettings(context: Context, romType: ChineseRomType): Boolean {
        val candidates: List<Intent> = when (romType) {
            ChineseRomType.HYPEROS_MIUI -> listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${SystemProtectionHelper.GMS_PACKAGE}")
                },
                Intent().apply {
                    component = ComponentName(
                        "com.miui.powerkeeper",
                        "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
                    )
                    putExtra("package_name", SystemProtectionHelper.GMS_PACKAGE)
                    putExtra("package_label", "Google Play Services")
                }
            )

            ChineseRomType.ORIGINOS_FUNTOUCH -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.vivo.abe",
                        "com.vivo.abe.third.ThirdAppBgPowerActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.powersaving",
                        "com.iqoo.powersaving.PowerSavingManagerActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.vivo.abe",
                        "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                    )
                },
                context.packageManager.getLaunchIntentForPackage("com.vivo.abe"),
                context.packageManager.getLaunchIntentForPackage("com.iqoo.powersaving"),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${SystemProtectionHelper.GMS_PACKAGE}")
                }
            ).filterNotNull()

            ChineseRomType.COLOROS_REALME -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.oplus.battery",
                        "com.oplus.powermanager.fuelgaue.PowerUsageModelActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.oplus.battery",
                        "com.oplus.powermanager.fuelgaue.PowerConsumptionActivity"
                    )
                },
                context.packageManager.getLaunchIntentForPackage("com.oplus.battery"),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${SystemProtectionHelper.GMS_PACKAGE}")
                }
            ).filterNotNull()

            ChineseRomType.GENERIC_ANDROID -> listOf(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${SystemProtectionHelper.GMS_PACKAGE}")
                }
            )
        }

        return launchFirstAvailable(context, candidates)
    }

    fun openOemAutostartSettings(context: Context, romType: ChineseRomType): Boolean {
        val candidates: List<Intent> = when (romType) {
            ChineseRomType.HYPEROS_MIUI -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"
                    )
                },
                Intent("miui.intent.action.OP_AUTO_START").apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                },
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
            )

            ChineseRomType.ORIGINOS_FUNTOUCH -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.BgStartUpManagerActivity"
                    )
                },
                context.packageManager.getLaunchIntentForPackage("com.vivo.permissionmanager"),
                context.packageManager.getLaunchIntentForPackage("com.iqoo.secure"),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            ).filterNotNull()

            ChineseRomType.COLOROS_REALME -> listOf(
                Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.oplus.safecenter",
                        "com.oplus.safecenter.permission.startup.StartupAppListActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.oppo.safe",
                        "com.oppo.safe.permission.startup.StartupAppListActivity"
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.oplus.battery",
                        "com.oplus.powermanager.fuelgaue.PowerControlActivity"
                    )
                },
                context.packageManager.getLaunchIntentForPackage("com.coloros.safecenter"),
                context.packageManager.getLaunchIntentForPackage("com.oplus.battery"),
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            ).filterNotNull()

            ChineseRomType.GENERIC_ANDROID -> listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                },
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            )
        }

        return launchFirstAvailable(context, candidates)
    }

    private fun launchFirstAvailable(context: Context, intents: List<Intent>): Boolean {
        val pm = context.packageManager
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(pm) != null) {
                    context.startActivity(intent)
                    return true
                }
            } catch (_: Throwable) {
            }
        }
        return false
    }
}
