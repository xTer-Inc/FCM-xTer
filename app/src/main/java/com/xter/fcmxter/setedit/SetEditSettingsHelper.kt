package com.xter.fcmxter.setedit

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.ChineseRomEngine
import com.xter.fcmxter.system.ChineseRomType
import com.xter.fcmxter.system.MilletWriteResult
import com.xter.fcmxter.system.SystemProtectionHelper

object SetEditSettingsHelper {

    private const val TAG = "SetEditSettingsHelper"
    const val MILLET_KEY = SystemProtectionHelper.MILLET_KEY
    val SYSTEM_SETTINGS_URI: Uri = Uri.parse("content://settings/system")
    val POWERKEEPER_URI: Uri = Uri.parse("content://com.miui.powerkeeper.configure/userTable")

    @Volatile
    var isInternalWriteInProgress: Boolean = false
        private set

    fun writeMilletWhitelist(
        context: Context,
        userSelectedPackages: Set<String>,
        explicitlyUnchecked: Set<String> = emptySet(),
        onDelayedVerification: ((MilletWriteResult) -> Unit)? = null
    ): MilletWriteResult {
        val appContext = context.applicationContext ?: context
        if (PreferencesRepository.isAccessBlockedSync(appContext)) {
            return SystemProtectionHelper.verifyMilletReadBack(
                writeAttempted = false,
                writtenValue = "",
                readBackValue = ""
            )
        }
        val cr = appContext.contentResolver
        val writeSettings = SystemProtectionHelper.hasWriteSettings(appContext)
        val writeSecure = SystemProtectionHelper.hasWriteSecureSettings(appContext)
        val isLegacyTarget = SystemProtectionHelper.isLegacyWriteSettingsTarget(appContext)

        val currentRaw = readSystemSettingDirect(appContext, MILLET_KEY)
            .ifBlank { SystemProtectionHelper.readMilletNoRestrict(appContext) }
        val finalValue = SystemProtectionHelper.buildMergedMilletWhitelist(
            existingRaw = currentRaw,
            userSelectedPackages = userSelectedPackages,
            explicitlyUnchecked = explicitlyUnchecked
        )

        if (!writeSettings && !writeSecure && !isLegacyTarget) {
            return SystemProtectionHelper.verifyMilletReadBack(
                writeAttempted = false,
                writtenValue = finalValue,
                readBackValue = currentRaw
            )
        }

        isInternalWriteInProgress = true
        try {
            executeMultiVectorSystemWrite(appContext, MILLET_KEY, finalValue)

            // Vector C: Xiaomi PowerKeeper Whitelist Sync (only on HyperOS/MIUI when provider exists)
            syncXiaomiPowerKeeperIfAvailable(appContext)
        } catch (t: Throwable) {
            Log.w(TAG, "writeMilletWhitelist multi-vector failure", t)
        } finally {
            isInternalWriteInProgress = false
        }

        // 250ms Anti-Strip Delayed Re-Assert & Verification
        try {
            Handler(Looper.getMainLooper()).postDelayed({
                val delayedResult = verifyAndAutoHeal(appContext, finalValue)
                onDelayedVerification?.invoke(delayedResult)
            }, 250L)
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to schedule 250ms anti-strip check", t)
        }

        val readBack = readSystemSettingDirect(appContext, MILLET_KEY)
        return SystemProtectionHelper.verifyMilletReadBack(
            writeAttempted = true,
            writtenValue = finalValue,
            readBackValue = readBack
        )
    }

    fun putSystemSettingDirect(context: Context, key: String, value: String): Boolean {
        if (key.isBlank()) return false
        val appContext = context.applicationContext ?: context
        if (PreferencesRepository.isAccessBlockedSync(appContext)) return false
        if (!SystemProtectionHelper.canSelfMaintainWhitelist(appContext) &&
            !SystemProtectionHelper.isLegacyWriteSettingsTarget(appContext)
        ) return false
        isInternalWriteInProgress = true
        return try {
            executeMultiVectorSystemWrite(appContext, key, value, writeLegacyKeys = (key == MILLET_KEY))
        } catch (t: Throwable) {
            Log.w(TAG, "putSystemSettingDirect failed for $key", t)
            false
        } finally {
            isInternalWriteInProgress = false
        }
    }

    private fun executeMultiVectorSystemWrite(
        appContext: Context,
        key: String,
        value: String,
        writeLegacyKeys: Boolean = true
    ): Boolean {
        val cr = appContext.contentResolver
        var anySucceeded = false

        // Vector A: MuntashirAkon/SetEdit Direct URI Update/Insert
        try {
            val values = ContentValues().apply {
                put("name", key)
                put("value", value)
            }
            val rows = cr.update(SYSTEM_SETTINGS_URI, values, "name=?", arrayOf(key))
            if (rows > 0) {
                anySucceeded = true
            } else {
                val inserted = cr.insert(SYSTEM_SETTINGS_URI, values)
                if (inserted != null) anySucceeded = true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Vector A update/insert failed for $key: ${t.javaClass.simpleName}", t)
        }

        // Vector B: Framework API & Provider Call
        try {
            if (Settings.System.putString(cr, key, value)) {
                anySucceeded = true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Vector B Settings.System.putString failed for $key: ${t.javaClass.simpleName}", t)
        }

        try {
            cr.call(
                SYSTEM_SETTINGS_URI,
                "PUT_system",
                key,
                Bundle().apply { putString("value", value) }
            )
            anySucceeded = true
        } catch (t: Throwable) {
            Log.w(TAG, "Vector B ContentResolver.call PUT_system failed for $key: ${t.javaClass.simpleName}", t)
        }

        if (writeLegacyKeys && key == MILLET_KEY) {
            try {
                Settings.System.putString(cr, SystemProtectionHelper.LEGACY_MILLET_KEY, value)
                Settings.System.putString(cr, SystemProtectionHelper.POWER_SAVE_PRE_CLEAN_KEY, value)
                Settings.System.putString(cr, SystemProtectionHelper.BACKGROUND_APP_LIST_KEY, value)
            } catch (t: Throwable) {
                Log.w(TAG, "Secondary HyperOS keys write failed: ${t.javaClass.simpleName}", t)
            }
        }

        return anySucceeded
    }

    private fun syncXiaomiPowerKeeperIfAvailable(appContext: Context) {
        val isHyperOsOrXiaomi = SystemProtectionHelper.isXiaomiDevice() ||
            ChineseRomEngine.detectRomProfile().romType == ChineseRomType.HYPEROS_MIUI
        if (!isHyperOsOrXiaomi) return

        val providerExists = try {
            appContext.packageManager.resolveContentProvider("com.miui.powerkeeper.configure", 0) != null
        } catch (_: Throwable) {
            false
        }
        if (!providerExists) return

        val cr = appContext.contentResolver
        SystemProtectionHelper.CORE_GMS_LOCATION_PACKAGES.forEach { pkg ->
            try {
                val cv = ContentValues().apply {
                    put("pkg_name", pkg)
                    put("is_enabled", 1)
                }
                val updated = cr.update(POWERKEEPER_URI, cv, "pkg_name=?", arrayOf(pkg))
                if (updated == 0) {
                    cr.insert(POWERKEEPER_URI, cv)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Vector C PowerKeeper sync skipped for $pkg: ${t.javaClass.simpleName}")
            }
        }
    }

    fun readSystemSettingDirect(context: Context, key: String): String {
        val appContext = context.applicationContext ?: context
        val cr = appContext.contentResolver
        try {
            cr.query(
                SYSTEM_SETTINGS_URI,
                arrayOf("value"),
                "name=?",
                arrayOf(key),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val v = cursor.getString(0)
                    if (!v.isNullOrBlank() && !v.equals("null", ignoreCase = true)) {
                        return v
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Direct query failed for $key: ${t.javaClass.simpleName}")
        }

        return try {
            Settings.System.getString(cr, key)
                ?.takeIf { !it.equals("null", ignoreCase = true) }
                .orEmpty()
        } catch (t: Throwable) {
            Log.w(TAG, "Settings.System.getString failed for $key: ${t.javaClass.simpleName}")
            ""
        }
    }

    private fun verifyAndAutoHeal(appContext: Context, expectedValue: String): MilletWriteResult {
        if (PreferencesRepository.isAccessBlockedSync(appContext)) {
            return SystemProtectionHelper.verifyMilletReadBack(
                writeAttempted = false,
                writtenValue = "",
                readBackValue = ""
            )
        }
        val initialReadBack = readSystemSettingDirect(appContext, MILLET_KEY)
        val verified = SystemProtectionHelper.verifyMilletReadBack(
            writeAttempted = true,
            writtenValue = expectedValue,
            readBackValue = initialReadBack
        )

        if (!verified.allCoreVerified &&
            (SystemProtectionHelper.canSelfMaintainWhitelist(appContext) ||
                SystemProtectionHelper.isLegacyWriteSettingsTarget(appContext))
        ) {
            isInternalWriteInProgress = true
            try {
                executeMultiVectorSystemWrite(appContext, MILLET_KEY, expectedValue)
            } catch (t: Throwable) {
                Log.w(TAG, "250ms re-assert write failed: ${t.javaClass.simpleName}", t)
            } finally {
                isInternalWriteInProgress = false
            }
        }

        val finalReadBack = readSystemSettingDirect(appContext, MILLET_KEY)
        return SystemProtectionHelper.verifyMilletReadBack(
            writeAttempted = true,
            writtenValue = expectedValue,
            readBackValue = finalReadBack
        )
    }

    fun generateAdbCommand(context: Context): String {
        val current = readSystemSettingDirect(context, MILLET_KEY)
        val value = if (current.isNotBlank()) {
            SystemProtectionHelper.buildMergedMilletWhitelist(current, emptySet())
        } else {
            SystemProtectionHelper.buildMergedMilletWhitelist(null, emptySet())
        }
        return "adb shell settings put system $MILLET_KEY \"$value\""
    }
}
