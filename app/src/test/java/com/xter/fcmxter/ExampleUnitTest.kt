package com.xter.fcmxter

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.xter.fcmxter.setedit.SettingItem
import com.xter.fcmxter.setedit.SettingTable
import com.xter.fcmxter.system.ChineseRomEngine
import com.xter.fcmxter.system.ChineseRomType
import com.xter.fcmxter.system.DeviceProtectionSnapshot
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.system.VietnamRegionDetector
import com.xter.fcmxter.cloud.AccessGateStatus
import com.xter.fcmxter.cloud.CloudConfigParser
import com.xter.fcmxter.cloud.RemoteForceUpdateConfig
import com.xter.fcmxter.ui.AppLanguage
import com.xter.fcmxter.ui.components.parseReleaseNotes
import com.xter.fcmxter.ui.getAppStrings
import com.xter.fcmxter.update.GitHubUpdateManager
import com.xter.fcmxter.ui.screens.BANK_ACCOUNT_NAME
import com.xter.fcmxter.ui.screens.BANK_ACCOUNT_NO
import com.xter.fcmxter.ui.screens.BANK_BIN
import com.xter.fcmxter.ui.screens.TRANSFER_APP_OPTIONS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ExampleUnitTest {

    @Test
    fun `first launch batch permissions match lean targetSdk 22 storage and notification permissions`() {
        val xiaomiPerms = SystemProtectionHelper.getFirstLaunchBatchPermissions(33, isXiaomi = true).toList()
        assertFalse(xiaomiPerms.contains("com.android.permission.GET_INSTALLED_APPS"))
        assertTrue(xiaomiPerms.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
        assertTrue(xiaomiPerms.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertEquals(2, xiaomiPerms.size)

        val aospApi34 = SystemProtectionHelper.getFirstLaunchBatchPermissions(34, isXiaomi = false).toList()
        assertFalse(aospApi34.contains("com.android.permission.GET_INSTALLED_APPS"))
        assertTrue(aospApi34.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
        assertTrue(aospApi34.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertTrue(aospApi34.contains(android.Manifest.permission.POST_NOTIFICATIONS))
        assertEquals(3, aospApi34.size)

        val aospLegacy = SystemProtectionHelper.getFirstLaunchBatchPermissions(31, isXiaomi = false).toList()
        assertTrue(aospLegacy.contains(android.Manifest.permission.READ_EXTERNAL_STORAGE))
        assertTrue(aospLegacy.contains(android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertEquals(2, aospLegacy.size)
    }

    @Test
    fun `setEdit repository models table types and items correctly`() {
        assertEquals("System", SettingTable.SYSTEM.title)
        assertEquals("Global", SettingTable.GLOBAL.title)
        assertEquals("Secure", SettingTable.SECURE.title)

        val item = SettingItem(
            name = SystemProtectionHelper.MILLET_KEY,
            value = "com.xter.fcmxter,com.google.android.gms",
            table = SettingTable.SYSTEM
        )
        assertEquals("MILLET_NO_RESTRICT_APP", item.name)
        assertEquals(SettingTable.SYSTEM, item.table)
        assertTrue(item.value.contains("com.xter.fcmxter"))
    }

    @Test
    fun `mandatory millet packages contain exact app and 5 core GMS and Location packages without force-injecting setedit`() {
        val coreGms = SystemProtectionHelper.CORE_GMS_LOCATION_PACKAGES
        assertEquals(5, coreGms.size)
        assertTrue(coreGms.contains("com.google.android.gms"))
        assertTrue(coreGms.contains("com.google.android.gms.persistent"))
        assertTrue(coreGms.contains("com.google.android.gsf"))
        assertTrue(coreGms.contains("com.google.android.location"))
        assertTrue(coreGms.contains("com.android.location.fused"))

        val mandatory = SystemProtectionHelper.MANDATORY_CORE_MILLET_PACKAGES
        assertEquals(6, mandatory.size)
        assertEquals(
            listOf(
                "com.xter.fcmxter",
                "com.google.android.gms",
                "com.google.android.gms.persistent",
                "com.google.android.gsf",
                "com.google.android.location",
                "com.android.location.fused"
            ),
            mandatory
        )
        assertFalse(mandatory.contains("io.github.muntashirakon.setedit"))
    }

    @Test
    fun `millet whitelist merger preserves order prevents duplicates and appends mandatory 6 at end`() {
        assertEquals("MILLET_NO_RESTRICT_APP", SystemProtectionHelper.MILLET_KEY)

        val parsed = SystemProtectionHelper.parseMilletPackages(
            "com.google.android.apps.maps, com.zing.zalo , null, , com.zing.zalo"
        )
        assertEquals(listOf("com.google.android.apps.maps", "com.zing.zalo"), parsed)

        val merged = SystemProtectionHelper.buildMergedMilletWhitelist(
            existingRaw = "com.google.android.apps.maps, com.zing.zalo, com.google.android.gms",
            userSelectedPackages = setOf("com.facebook.orca", "com.zing.zalo", "  "),
            explicitlyUnchecked = setOf("com.google.android.apps.maps")
        )
        val mergedList = SystemProtectionHelper.parseMilletPackages(merged)

        // Strictly comma-separated with NO spaces after commas
        assertFalse(merged.contains(", "))
        assertFalse(merged.contains(" "))
        // Does not force-inject setedit when user never checked it
        assertFalse(mergedList.contains("io.github.muntashirakon.setedit"))
        // Respects explicit uncheck
        assertFalse(mergedList.contains("com.google.android.apps.maps"))
        // Preserves checked + non-unchecked existing
        assertTrue(mergedList.contains("com.facebook.orca"))
        assertTrue(mergedList.contains("com.zing.zalo"))
        // Mandatory 6 packages always appended at the very end without duplicates
        assertEquals(
            SystemProtectionHelper.MANDATORY_CORE_MILLET_PACKAGES,
            mergedList.takeLast(6)
        )

        val verified = SystemProtectionHelper.verifyMilletReadBack(
            writeAttempted = true,
            writtenValue = merged,
            readBackValue = merged
        )
        assertTrue(verified.writeSucceeded)
        assertTrue(verified.allCoreVerified)
        assertEquals(5, verified.coreGmsFoundCount)

        val stripped = SystemProtectionHelper.verifyMilletReadBack(
            writeAttempted = true,
            writtenValue = merged,
            readBackValue = "com.facebook.orca,com.xter.fcmxter,com.google.android.gms"
        )
        assertFalse(stripped.writeSucceeded)
        assertFalse(stripped.allCoreVerified)
        assertEquals(1, stripped.coreGmsFoundCount)
    }

    @Test
    fun `vietnam region detector identifies VN country codes and locales`() {
        assertTrue(VietnamRegionDetector.isCountryCodeVietnam("vn"))
        assertTrue(VietnamRegionDetector.isCountryCodeVietnam(" VN "))
        assertFalse(VietnamRegionDetector.isCountryCodeVietnam("US"))
        assertFalse(VietnamRegionDetector.isCountryCodeVietnam(null))

        assertTrue(
            VietnamRegionDetector.isAnyLocaleVietnam(
                listOf(
                    Locale.US,
                    Locale.Builder().setLanguage("en").setRegion("VN").build()
                )
            )
        )
        assertTrue(
            VietnamRegionDetector.isAnyLocaleVietnam(
                listOf(Locale.Builder().setLanguage("vi").setRegion("US").build())
            )
        )
        assertFalse(VietnamRegionDetector.isAnyLocaleVietnam(listOf(Locale.US, Locale.JAPAN)))
    }

    @Test
    fun `vietqr constants and transfer app options produce expected format`() {
        assertEquals("970422", BANK_BIN)
        assertEquals("0394783249", BANK_ACCOUNT_NO)
        assertEquals("TRAN HUNG NGUYEN", BANK_ACCOUNT_NAME)
        assertEquals(11, TRANSFER_APP_OPTIONS.size)
        assertTrue(TRANSFER_APP_OPTIONS.any { it.packageName == "com.mbmobile" })
        assertTrue(TRANSFER_APP_OPTIONS.any { it.packageName == "com.VCB" })
        assertTrue(TRANSFER_APP_OPTIONS.any { it.packageName == "com.mservice.momotransfer" })
        assertTrue(TRANSFER_APP_OPTIONS.any { it.packageName == "vn.com.vng.zalopay" })
    }

    @Test
    fun `v100 localized strings support 8 languages and SetEdit and FCM diagnostic features`() {
        val languages = AppLanguage.values()
        assertEquals(8, languages.size)

        for (lang in languages) {
            val strings = getAppStrings(lang)
            assertEquals("FCM xTer", strings.appTitle)
            assertEquals("© 2026 xTer", strings.copyrightFooter)
            assertNotNull(strings.tabHome)
            assertNotNull(strings.tabSetEdit)
            assertNotNull(strings.tabDevice)
            assertNotNull(strings.tabDonate)
            assertNotNull(strings.tabProfile)
            assertNotNull(strings.fcmDiagnosticsCardTitle)
            assertNotNull(strings.setEditTitle)
        }

        val en = getAppStrings(AppLanguage.EN)
        val vi = getAppStrings(AppLanguage.VI)
        assertEquals("Fix China ROM Notifications", en.appSubtitle)
        assertEquals("Fix thông báo ROM China", vi.appSubtitle)
        assertEquals("SetEdit", en.tabSetEdit)
        assertEquals("SetEdit", vi.tabSetEdit)
        assertTrue(en.fcmDiagnosticsCardTitle.contains("FCM"))
        assertTrue(vi.fcmDiagnosticsCardTitle.contains("FCM"))
        assertTrue(en.currentWhitelistTitle.contains("MILLET_NO_RESTRICT_APP"))
        assertTrue(vi.currentWhitelistTitle.contains("MILLET_NO_RESTRICT_APP"))
        assertTrue(vi.setupRestrictedNote.contains("Cho phép cài đặt bị hạn chế"))
    }

    @Test
    fun `fcm keep alive defines all reference heartbeat broadcast intents`() {
        val actions = SystemProtectionHelper.FCM_HEARTBEAT_ACTIONS
        assertTrue(actions.contains("com.google.android.intent.action.GTALK_HEARTBEAT"))
        assertTrue(actions.contains("com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE"))
        assertTrue(actions.contains("com.google.android.intent.action.MCS_MCS_CONNECTION_SERVICE_STARTED"))
        assertTrue(actions.contains("com.google.android.gms.gcm.ACTION_CHECK_QUEUE"))
        assertTrue(actions.contains("com.google.android.c2dm.intent.REGISTER"))
    }

    @Test
    fun `github ota semver comparator detects newer releases and ignores same build suffixes`() {
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.27.1", "1.2.26"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.26.1", "1.2.25"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.25.1", "1.2.24"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.24.1", "1.2.23"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.23.1", "1.2.22"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.22.1", "1.2.21"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.21.1", "1.2.20"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.20.1", "1.2.19"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.19.1", "1.2.18"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.18.1", "1.2.17"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.17.1", "1.2.16"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.16.1", "1.2.15"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.15.1", "1.2.11"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.2.11.1", "1.1.27"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.0.27", "1.0.26"))
        assertTrue(GitHubUpdateManager.isNewerVersion("v1.0.3", "1.0.2"))
        assertTrue(GitHubUpdateManager.isNewerVersion("2.0.0", "1.0.2"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.2.27", "1.2.27"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.2.27.42", "1.2.27"))
        assertFalse(GitHubUpdateManager.isNewerVersion("v1.2.26", "1.2.27"))
        assertEquals(FontFamily.SansSerif, com.xter.fcmxter.ui.theme.AppTypography.bodyMedium.fontFamily)
        assertEquals(FontFamily.SansSerif, com.xter.fcmxter.ui.theme.AppTypography.titleLarge.fontFamily)
        assertEquals(6, SystemProtectionHelper.MANDATORY_CORE_MILLET_PACKAGES.size)
        assertEquals(5, SystemProtectionHelper.CORE_GMS_LOCATION_PACKAGES.size)
        assertEquals(600L, com.xter.fcmxter.service.FcmNetworkPulseVpnService.PULSE_DURATION_MS)
    }

    @Test
    fun `chinese rom engine classifies hyperos originos coloros and builds shizuku wake commands`() {
        val hyperOs = ChineseRomEngine.classifyRom(
            manufacturer = "Xiaomi",
            brand = "Redmi",
            miOsProp = "OS2.0.4.0"
        )
        assertEquals(ChineseRomType.HYPEROS_MIUI, hyperOs.romType)
        assertTrue(hyperOs.usesMilletTable)
        assertTrue(hyperOs.oemDisplayName.contains("HyperOS"))

        val originOs = ChineseRomEngine.classifyRom(
            manufacturer = "vivo",
            brand = "iQOO",
            vivoProp = "OriginOS 5"
        )
        assertEquals(ChineseRomType.ORIGINOS_FUNTOUCH, originOs.romType)
        assertFalse(originOs.usesMilletTable)
        assertTrue(originOs.oemDisplayName.contains("OriginOS"))

        val colorOs = ChineseRomEngine.classifyRom(
            manufacturer = "OPPO",
            brand = "realme",
            realmeProp = "V6.0"
        )
        assertEquals(ChineseRomType.COLOROS_REALME, colorOs.romType)
        assertFalse(colorOs.usesMilletTable)
        assertTrue(colorOs.oemDisplayName.contains("Realme"))

        val hyperOsScript = ChineseRomEngine.buildPrivilegedShizukuWakeScript(ChineseRomType.HYPEROS_MIUI)
        assertTrue(hyperOsScript.contains("cmd deviceidle whitelist +com.google.android.gms"))
        assertTrue(hyperOsScript.contains("cmd deviceidle whitelist +com.xiaomi.location.fused"))
        assertTrue(hyperOsScript.contains("RUN_ANY_IN_BACKGROUND allow"))
        assertTrue(hyperOsScript.contains("am set-standby-bucket com.google.android.gms active"))
    }

    @Test
    fun `parseReleaseNotes strips raw markdown symbols and formats headers bullets bold italic and code`() {
        val raw = "### Có gì mới trong FCM xTer v1.0.27:\r\n" +
            "- **Động cơ 3 tầng (`FcmNetworkPulseVpnService`):** *Không cần* Chế độ máy bay.\r\n" +
            "  1. **Tầng 1:** Xung `10.255.255.1/32` 600ms."

        val parsed = parseReleaseNotes(raw)
        val text = parsed.text

        assertFalse(text.contains("###"))
        assertFalse(text.contains("**"))
        assertFalse(text.contains("*"))
        assertFalse(text.contains("`"))
        assertTrue(text.contains("Có gì mới trong FCM xTer v1.0.27:"))
        assertTrue(text.contains("•  Động cơ 3 tầng (FcmNetworkPulseVpnService): Không cần Chế độ máy bay."))
        assertTrue(text.contains("1. Tầng 1: Xung 10.255.255.1/32 600ms."))

        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
        assertTrue(parsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic })
        assertTrue(parsed.spanStyles.any { it.item.fontFamily == FontFamily.Monospace })
    }

    @Test
    fun `device protection snapshot marks overall protected only when writeSettings, background, app and gms location ready`() {
        val protected = DeviceProtectionSnapshot(
            fcmZeroWhitelisted = true,
            milletContainsApp = true,
            fcmZeroAutostartGranted = false,
            autostartCheckSupported = false,
            selfMaintenanceGranted = true,
            writeSettingsGranted = true,
            batteryOptimizationIgnored = true,
            automaticProtectionEnabled = true,
            requiredGmsItemsReady = true,
            persistentNotificationActive = false,
            rawMilletNoRestrict = "com.xter.fcmxter,com.google.android.gms,com.android.location.fused"
        )
        assertTrue(protected.isBackgroundReady)
        assertTrue(protected.isOverallProtected)

        val missingGmsLocation = protected.copy(requiredGmsItemsReady = false)
        assertFalse(missingGmsLocation.isOverallProtected)

        val missingBatteryAndAutostart = protected.copy(batteryOptimizationIgnored = false)
        assertFalse(missingBatteryAndAutostart.isBackgroundReady)
        assertFalse(missingBatteryAndAutostart.isOverallProtected)

        val originOsProfile = ChineseRomEngine.classifyRom(
            manufacturer = "vivo",
            brand = "iQOO",
            vivoProp = "OriginOS 5"
        )
        val originOsProtected = DeviceProtectionSnapshot(
            fcmZeroWhitelisted = true,
            milletContainsApp = false,
            fcmZeroAutostartGranted = false,
            autostartCheckSupported = false,
            selfMaintenanceGranted = true,
            writeSettingsGranted = true,
            batteryOptimizationIgnored = false,
            automaticProtectionEnabled = true,
            requiredGmsItemsReady = true,
            persistentNotificationActive = true,
            rawMilletNoRestrict = "",
            romProfile = originOsProfile
        )
        assertTrue(originOsProtected.isBackgroundReady)
        assertTrue(originOsProtected.isOverallProtected)
    }

    @Test
    fun `cloud config parser safely coerces numeric strings access states and force update`() {
        assertEquals(1224L, CloudConfigParser.parseLongField(1224))
        assertEquals(1225L, CloudConfigParser.parseLongField(" 1225 "))
        assertEquals(0L, CloudConfigParser.parseLongField("invalid"))
        assertTrue(CloudConfigParser.parseBooleanField(true))
        assertTrue(CloudConfigParser.parseBooleanField("true"))
        assertFalse(CloudConfigParser.parseBooleanField("false"))

        assertEquals(AccessGateStatus.APPROVED, CloudConfigParser.parseAccessControlStatus(null))
        assertEquals(AccessGateStatus.APPROVED, CloudConfigParser.parseAccessControlStatus("approved"))
        assertEquals(AccessGateStatus.BANNED, CloudConfigParser.parseAccessControlStatus("banned"))
        assertEquals(AccessGateStatus.DELETED, CloudConfigParser.parseAccessControlStatus("deleted"))
        assertEquals(AccessGateStatus.PENDING_APPROVAL, CloudConfigParser.parseAccessControlStatus("pending_approval"))

        val mustUpdate = RemoteForceUpdateConfig(
            forceUpdate = true,
            minSupportedVersionCode = 1226L,
            latestVersionCode = 1227L,
            latestVersionName = "1.2.27",
            downloadUrl = "https://example.com/default.apk",
            apkUrlLegacy = "https://example.com/legacy.apk",
            apkUrlAndroid14 = "https://example.com/android14.apk"
        )
        assertTrue(CloudConfigParser.shouldForceUpdate(mustUpdate, 1225L))
        assertTrue(CloudConfigParser.shouldForceUpdate(mustUpdate, 1226L))
        assertFalse(CloudConfigParser.shouldForceUpdate(mustUpdate, 1227L))
        assertFalse(CloudConfigParser.shouldForceUpdate(mustUpdate.copy(forceUpdate = false), 1220L))
        assertEquals("https://example.com/legacy.apk", mustUpdate.resolveDownloadUrl("legacy"))
        assertEquals("https://example.com/android14.apk", mustUpdate.resolveDownloadUrl("android14"))
    }

    @Test
    fun `google sign in error formatter includes status codes messages and sha1 hint`() {
        assertEquals("FCMxTerAuth", com.xter.fcmxter.cloud.FirebaseCloudRepository.TAG_AUTH)
        assertEquals(
            "745049869859-kidc8d0qmhks9ivs2j67gq5o0qi5jml0.apps.googleusercontent.com",
            com.xter.fcmxter.cloud.FirebaseCloudRepository.FALLBACK_WEB_CLIENT_ID
        )

        val err10 = com.xter.fcmxter.cloud.FirebaseCloudRepository.formatGoogleSignInError(
            statusCode = 10,
            exceptionClass = "ApiException",
            rawMessage = "10: DEVELOPER_ERROR"
        )
        assertTrue(err10.contains("10"))
        assertTrue(err10.contains("DEVELOPER_ERROR"))
        assertTrue(err10.contains("Lỗi SHA-1 chưa được thêm vào Firebase Console"))

        val err12501 = com.xter.fcmxter.cloud.FirebaseCloudRepository.formatGoogleSignInError(
            statusCode = 12501,
            exceptionClass = "GetCredentialCancellationException",
            exceptionType = "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
            rawMessage = "Cancelled by user"
        )
        assertTrue(err12501.contains("12501"))
        assertTrue(err12501.contains("Cancelled by user"))

        val errCred = com.xter.fcmxter.cloud.FirebaseCloudRepository.formatGoogleSignInError(
            exceptionClass = "NoCredentialException",
            exceptionType = "android.credentials.GetCredentialException.TYPE_NO_CREDENTIAL",
            rawMessage = "No credentials available"
        )
        assertTrue(errCred.contains("NoCredentialException"))
        assertTrue(errCred.contains("No credentials available"))

        val viStrings = getAppStrings(AppLanguage.VI)
        assertEquals(
            "Thiết bị này (ID: abc123def456) đã bị Admin cấm và đóng băng mọi tính năng fix thông báo.",
            viStrings.gateBannedMessageWithId("abc123def456")
        )
    }

    @Test
    fun `v1227 formats soc marketing name hyperos version region model and localized devcheck strings`() {
        val soc = com.xter.fcmxter.cloud.DeviceSpecsCollector.formatSocName(
            socVendor = "QTI",
            socModel = "SM8635",
            boardProp = "cliffs",
            cpuInfoHw = "",
            hardwareFallback = ""
        )
        assertEquals("Snapdragon 8s Gen 3 (QTI SM8635)", soc)

        val hyperVer = ChineseRomEngine.formatHyperOsVersion(
            miOsProp = "OS2.0",
            miOsIncrementalProp = "OS4.0.5.0.WNACNXM",
            miuiProp = "V816"
        )
        assertEquals("HyperOS 4.0.5.0", hyperVer)

        val cnRegion = ChineseRomEngine.resolveDeviceDisplayAndRegion(
            manufacturer = "Xiaomi",
            brand = "Xiaomi",
            model = "2410DPN6CC",
            codeName = "haotian",
            modDeviceProp = "haotian",
            hwcProp = "CN",
            buildIncrementalProp = "OS2.0.105.0.VOBCNXM"
        )
        assertEquals("Xiaomi 15 Pro", cnRegion.first)
        assertEquals("Xiaomi 15 Pro (China)", cnRegion.second)

        val globalRegion = ChineseRomEngine.resolveDeviceDisplayAndRegion(
            manufacturer = "Xiaomi",
            brand = "Xiaomi",
            model = "24129PN74G",
            codeName = "dada",
            modDeviceProp = "dada_global",
            hwcProp = "GLOBAL",
            buildIncrementalProp = "OS2.0.102.0.VOCMIXM"
        )
        assertEquals("Xiaomi 15", globalRegion.first)
        assertEquals("Xiaomi 15 (Global)", globalRegion.second)

        val vi = getAppStrings(AppLanguage.VI)
        assertEquals("Nhà sản xuất", vi.devCheckManufacturer)
        assertEquals("Vị trí", vi.devCheckLocation)
        assertEquals("Thông báo chung", vi.notificationsTabGlobal)
        assertEquals("Thông báo của tôi", vi.notificationsTabMine)

        val en = getAppStrings(AppLanguage.EN)
        assertEquals("Manufacturer", en.devCheckManufacturer)
        assertEquals("Location", en.devCheckLocation)
        assertEquals("General", en.notificationsTabGlobal)
        assertEquals("My Messages", en.notificationsTabMine)
    }

    @Test
    fun testDeviceModelMapperResolvesMarketingNamesWithRegion() {
        val iqoo = ChineseRomEngine.resolveDeviceDisplayAndRegion(
            manufacturer = "vivo",
            brand = "vivo",
            model = "V2352A",
            codeName = "PD2352",
            vivoOverseasProp = "no",
            marketNameProp = "V2352A"
        )
        assertEquals("iQOO Z9 Turbo", iqoo.first)
        assertEquals("iQOO Z9 Turbo (China)", iqoo.second)

        val redmi = ChineseRomEngine.resolveDeviceDisplayAndRegion(
            manufacturer = "Xiaomi",
            brand = "Redmi",
            model = "2312DRAABC",
            codeName = "emerald",
            hwcProp = "CN",
            buildIncrementalProp = "OS2.0.2.0.VNFCNXM"
        )
        assertEquals("Redmi Note 13 Pro 5G", redmi.first)
        assertEquals("Redmi Note 13 Pro 5G (China)", redmi.second)

        val xm15Pro = ChineseRomEngine.resolveDeviceDisplayAndRegion(
            manufacturer = "Xiaomi",
            brand = "Xiaomi",
            model = "2410DPN6CC",
            codeName = "haotian",
            hwcProp = "CN",
            buildIncrementalProp = "OS2.0.105.0.VOBCNXM"
        )
        assertEquals("Xiaomi 15 Pro", xm15Pro.first)
        assertEquals("Xiaomi 15 Pro (China)", xm15Pro.second)
    }
}
