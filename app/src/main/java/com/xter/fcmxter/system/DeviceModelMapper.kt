package com.xter.fcmxter.system

import java.util.Locale

/**
 * Maps raw Android hardware model codes (Build.MODEL / Build.DEVICE) to human-readable
 * marketing names across Xiaomi/Redmi/POCO, Vivo/iQOO, and OPPO/OnePlus/Realme devices.
 */
object DeviceModelMapper {

    private val MODEL_CODE_TO_MARKETING_NAME: Map<String, String> = mapOf(
        // --- Xiaomi 15 Series ---
        "2410DPN6CC" to "Xiaomi 15 Pro",
        "2410DPN6CG" to "Xiaomi 15 Pro",
        "HAOTIAN" to "Xiaomi 15 Pro",
        "24129PN74C" to "Xiaomi 15",
        "24129PN74G" to "Xiaomi 15",
        "24129PN74I" to "Xiaomi 15",
        "DADA" to "Xiaomi 15",
        "25010PN30C" to "Xiaomi 15 Ultra",
        "25010PN30G" to "Xiaomi 15 Ultra",
        "XUANYUAN" to "Xiaomi 15 Ultra",
        "25042PN24C" to "Xiaomi 15S Pro",

        // --- Xiaomi 14 Series ---
        "23127PN0CC" to "Xiaomi 14",
        "23127PN0CG" to "Xiaomi 14",
        "HOUJI" to "Xiaomi 14",
        "23116PN5BC" to "Xiaomi 14 Pro",
        "23116PN5BG" to "Xiaomi 14 Pro",
        "SHENNONG" to "Xiaomi 14 Pro",
        "24030PN60C" to "Xiaomi 14 Ultra",
        "24030PN60G" to "Xiaomi 14 Ultra",
        "AURORA" to "Xiaomi 14 Ultra",
        "24053PY09C" to "Xiaomi 14 Civi",
        "24053PY09I" to "Xiaomi 14 Civi",
        "2407FPN8EG" to "Xiaomi 14T",
        "2407FPN8ER" to "Xiaomi 14T",
        "2407FRK8EC" to "Xiaomi 14T Pro",
        "2407FRK8EG" to "Xiaomi 14T Pro",

        // --- Xiaomi 13 / 12 / 11 / MIX / Civi Series ---
        "2211133C" to "Xiaomi 13",
        "2211133G" to "Xiaomi 13",
        "FUXI" to "Xiaomi 13",
        "2210132C" to "Xiaomi 13 Pro",
        "2210132G" to "Xiaomi 13 Pro",
        "NUWA" to "Xiaomi 13 Pro",
        "2304FPN6DC" to "Xiaomi 13 Ultra",
        "2304FPN6DG" to "Xiaomi 13 Ultra",
        "ISHTAR" to "Xiaomi 13 Ultra",
        "2306EPN60G" to "Xiaomi 13T",
        "23078PND5G" to "Xiaomi 13T Pro",
        "2201123C" to "Xiaomi 12",
        "2201123G" to "Xiaomi 12",
        "2201122C" to "Xiaomi 12 Pro",
        "2201122G" to "Xiaomi 12 Pro",
        "2203121C" to "Xiaomi 12S Ultra",
        "2206123SC" to "Xiaomi 12S",
        "2206122SC" to "Xiaomi 12S Pro",
        "2405CPX3DC" to "Xiaomi MIX Flip",
        "2405CPX3DG" to "Xiaomi MIX Flip",
        "24072PX77C" to "Xiaomi MIX Fold 4",
        "2308CPXD0C" to "Xiaomi MIX Fold 3",
        "24031PN0DC" to "Xiaomi Civi 4 Pro",
        "23046PNC9C" to "Xiaomi Civi 3",

        // --- Redmi K / Turbo Series ---
        "24122RKC7C" to "Redmi K80",
        "24117RK2CC" to "Redmi K80 Pro",
        "23113RKC6C" to "Redmi K70",
        "23117RK66C" to "Redmi K70 Pro",
        "2311DRK48C" to "Redmi K70E",
        "2407FRK8C" to "Redmi K70 Ultra",
        "22127RK46C" to "Redmi K60",
        "22122RK93C" to "Redmi K60 Pro",
        "23013RK75C" to "Redmi K60E",
        "23078RKD5C" to "Redmi K60 Ultra",
        "22021211RC" to "Redmi K50",
        "22011211C" to "Redmi K50 Pro",
        "22081212C" to "Redmi K50 Ultra",
        "24069RA21C" to "Redmi Turbo 3",
        "24129RT7CC" to "Redmi Turbo 4",

        // --- Redmi Note 14 / 13 / 12 Series ---
        "24094RAD4C" to "Redmi Note 14 Pro",
        "24094RAD4G" to "Redmi Note 14 Pro",
        "24115RA8EC" to "Redmi Note 14 Pro+",
        "24115RA8EG" to "Redmi Note 14 Pro+",
        "2312DRAABC" to "Redmi Note 13 Pro 5G",
        "2312CRAD3C" to "Redmi Note 13 Pro",
        "2312DRA50C" to "Redmi Note 13 Pro",
        "2312DRA50G" to "Redmi Note 13 Pro",
        "2312DRA50I" to "Redmi Note 13 Pro",
        "23090RA98C" to "Redmi Note 13 Pro+",
        "23090RA98G" to "Redmi Note 13 Pro+",
        "23090RA98I" to "Redmi Note 13 Pro+",
        "2312DRAABG" to "Redmi Note 13",
        "23124RA7EO" to "Redmi Note 13",
        "22101316C" to "Redmi Note 12 Pro",
        "22101316G" to "Redmi Note 12 Pro",
        "22101316UCP" to "Redmi Note 12 Pro+",
        "22101316UG" to "Redmi Note 12 Pro+",
        "23049RAD8C" to "Redmi Note 12 Turbo",

        // --- POCO Series ---
        "24069PC21G" to "POCO F6",
        "24069PC21I" to "POCO F6",
        "23113RKC6G" to "POCO F6 Pro",
        "23049PCD8G" to "POCO F5",
        "23013PC75G" to "POCO F5 Pro",
        "23122PCD1G" to "POCO X6 5G",
        "2311DRK48G" to "POCO X6 Pro 5G",
        "2412DPC0AG" to "POCO X7 Pro",
        "2312FPCA6G" to "POCO M6 Pro",

        // --- Vivo / iQOO Series ---
        "V2352A" to "iQOO Z9 Turbo",
        "V2417A" to "iQOO Z9 Turbo+",
        "V2436A" to "iQOO Z9 Turbo Endurance",
        "V2361A" to "iQOO Z9",
        "V2361GA" to "iQOO Z9x",
        "I2302" to "iQOO Z9",
        "I2219" to "iQOO Z9x",
        "V2429A" to "iQOO 13",
        "I2401" to "iQOO 13",
        "V2307A" to "iQOO 12",
        "V2329A" to "iQOO 12 Pro",
        "I2220" to "iQOO 12",
        "V2241A" to "iQOO 11",
        "V2242A" to "iQOO 11 Pro",
        "V2254A" to "iQOO 11S",
        "V2425A" to "iQOO Neo 10 Pro",
        "V2426A" to "iQOO Neo 10",
        "V2338A" to "iQOO Neo 9",
        "V2339A" to "iQOO Neo 9 Pro",
        "V2339FA" to "iQOO Neo 9S Pro",
        "V2403A" to "iQOO Neo 9S Pro+",
        "V2238A" to "iQOO Neo 7",
        "V2271A" to "iQOO Neo 8",
        "V2272A" to "iQOO Neo 8 Pro",
        "V2408A" to "vivo X200 Pro",
        "V2415A" to "vivo X200",
        "V2419A" to "vivo X200 Pro mini",
        "V2405A" to "vivo X200",
        "V2324A" to "vivo X100 Pro",
        "V2309A" to "vivo X100",
        "V2366GA" to "vivo X100 Ultra",
        "V2359A" to "vivo X100s",
        "V2324HA" to "vivo X100s Pro",
        "V2337A" to "vivo X Fold3",
        "V2303A" to "vivo X Fold3 Pro",
        "V2241HA" to "vivo X90",
        "V2242A" to "vivo X90 Pro",
        "V2227A" to "vivo X90 Pro+",

        // --- OPPO / OnePlus / Realme Series ---
        "PKB110" to "OPPO Find X8",
        "PKC110" to "OPPO Find X8 Pro",
        "PHZ110" to "OPPO Find X7",
        "PHY110" to "OPPO Find X7 Ultra",
        "PGFM10" to "OPPO Find X6",
        "PGEM10" to "OPPO Find X6 Pro",
        "CPH2651" to "OPPO Find X8",
        "CPH2659" to "OPPO Find X8 Pro",
        "PJZ110" to "OnePlus 13",
        "CPH2653" to "OnePlus 13",
        "PJD110" to "OnePlus 12",
        "CPH2581" to "OnePlus 12",
        "CPH2583" to "OnePlus 12",
        "PHB110" to "OnePlus 11",
        "CPH2449" to "OnePlus 11",
        "PKG110" to "OnePlus Ace 5",
        "PKR110" to "OnePlus Ace 5 Pro",
        "PJE110" to "OnePlus Ace 3",
        "PJX110" to "OnePlus Ace 3 Pro",
        "PJF110" to "OnePlus Ace 3V",
        "PHK110" to "OnePlus Ace 2",
        "PJA110" to "OnePlus Ace 2 Pro",
        "RMX5010" to "Realme GT 7 Pro",
        "RMX3800" to "Realme GT 6",
        "RMX3851" to "Realme GT 6",
        "RMX3820" to "Realme GT 5",
        "RMX3888" to "Realme GT 5 Pro",
        "RMX3852" to "Realme GT Neo 6",
        "RMX3850" to "Realme GT Neo 6 SE",
        "RMX3706" to "Realme GT Neo 5",
        "RMX3700" to "Realme GT Neo 5 SE"
    )

    fun resolveMarketingName(
        model: String,
        codeName: String = "",
        marketNameProp: String = ""
    ): String? {
        val normModel = model.trim().uppercase(Locale.ROOT)
        val normCode = codeName.trim().uppercase(Locale.ROOT)

        MODEL_CODE_TO_MARKETING_NAME[normModel]?.let { return it }
        MODEL_CODE_TO_MARKETING_NAME[normCode]?.let { return it }

        val cleanProp = marketNameProp.trim()
        if (cleanProp.isNotBlank() && !cleanProp.equals(model.trim(), ignoreCase = true)) {
            return cleanProp
        }
        return null
    }

    fun formatDisplayName(
        manufacturer: String,
        brand: String,
        model: String,
        codeName: String = "",
        marketNameProp: String = ""
    ): String {
        resolveMarketingName(
            model = model,
            codeName = codeName,
            marketNameProp = marketNameProp
        )?.let { return it }

        val m = model.trim()
        val b = brand.trim().ifBlank { manufacturer.trim() }
        return when {
            m.isBlank() -> b.ifBlank { "Android Device" }
            b.isNotBlank() && !m.contains(b, ignoreCase = true) ->
                "${b.replaceFirstChar { it.titlecase(Locale.ROOT) }} $m"
            else -> m
        }
    }

    fun formatWithRegion(displayName: String, regionLabel: String): String {
        val cleanName = displayName.trim()
        val cleanRegion = regionLabel.trim()
        if (cleanRegion.isBlank()) return cleanName
        if (cleanName.endsWith("($cleanRegion)", ignoreCase = true)) return cleanName
        return "$cleanName ($cleanRegion)"
    }
}
