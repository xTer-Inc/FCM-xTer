package com.xter.fcmxter.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.xter.fcmxter.data.PreferencesRepository
import kotlinx.coroutines.delay
import moe.shizuku.server.IShizukuService
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

data class ShellResult(
    val exitCode: Int,
    val output: String
) {
    val isSuccess: Boolean get() = exitCode == 0
}

/**
 * Centralized Shizuku shell execution and privileged permission helpers for FCM xTer.
 */
object ShizukuShellHelper {

    fun isShizukuRunning(): Boolean = SystemProtectionHelper.isShizukuRunning()

    fun isShizukuGranted(): Boolean = SystemProtectionHelper.isShizukuGranted()

    fun requestShizukuPermission(requestCode: Int = 1003): Boolean =
        SystemProtectionHelper.requestShizukuPermissionIfRunning(requestCode)

    fun hasReadLogsPermission(context: Context): Boolean {
        return runCatching {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_LOGS
            ) == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    }

    fun exec(command: String, timeoutMs: Long = 3_500L): ShellResult? {
        if (!isShizukuGranted()) return null
        return runCatching {
            val binder = Shizuku.getBinder() ?: return@runCatching null
            val service = IShizukuService.Stub.asInterface(binder) ?: return@runCatching null
            val process = service.newProcess(arrayOf("sh", "-c", command), null, null)
                ?: return@runCatching null
            try {
                val outBuilder = StringBuilder()
                runCatching {
                    val input = process.inputStream
                    if (input != null) {
                        val reader = BufferedReader(InputStreamReader(android.os.ParcelFileDescriptor.AutoCloseInputStream(input)))
                        var line: String?
                        var linesRead = 0
                        while (reader.readLine().also { line = it } != null && linesRead < 64) {
                            if (outBuilder.isNotEmpty()) outBuilder.append('\n')
                            outBuilder.append(line)
                            linesRead++
                        }
                    }
                }
                val finished = process.waitForTimeout(timeoutMs, "MILLISECONDS")
                val code = if (finished) process.exitValue() else -1
                ShellResult(code, outBuilder.toString().trim())
            } finally {
                runCatching { process.destroy() }
            }
        }.getOrNull()
    }

    fun putSetting(
        context: Context,
        table: String,
        key: String,
        value: String
    ): Boolean {
        val appCtx = context.applicationContext ?: context
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) return false

        val canDirect = when (table) {
            "secure", "global" -> SystemProtectionHelper.hasWriteSecureSettings(appCtx)
            "system" -> SystemProtectionHelper.hasWriteSettings(appCtx)
            else -> false
        }
        if (canDirect) {
            val directOk = runCatching {
                when (table) {
                    "secure" -> Settings.Secure.putString(appCtx.contentResolver, key, value)
                    "global" -> Settings.Global.putString(appCtx.contentResolver, key, value)
                    "system" -> Settings.System.putString(appCtx.contentResolver, key, value)
                    else -> false
                }
            }.getOrDefault(false)
            if (directOk) return true
        }

        if (isShizukuGranted()) {
            val escaped = value.replace("'", "'\\''")
            val res = exec("settings put $table $key '$escaped'")
            if (res?.isSuccess == true) return true
        }
        return false
    }

    fun getSetting(context: Context, table: String, key: String): String {
        val appCtx = context.applicationContext ?: context
        val direct = runCatching {
            when (table) {
                "secure" -> Settings.Secure.getString(appCtx.contentResolver, key)
                "global" -> Settings.Global.getString(appCtx.contentResolver, key)
                "system" -> Settings.System.getString(appCtx.contentResolver, key)
                else -> null
            }
        }.getOrNull()
        if (!direct.isNullOrBlank()) return direct

        if (isShizukuGranted()) {
            val res = exec("settings get $table $key")
            if (res?.isSuccess == true && res.output != "null") {
                return res.output.trim()
            }
        }
        return ""
    }

    fun grantAllSelfPermissionsViaShizuku(context: Context): Boolean {
        if (!isShizukuGranted()) return false
        val pkg = context.packageName
        val cmd = buildString {
            append("pm grant $pkg android.permission.WRITE_SECURE_SETTINGS; ")
            append("pm grant $pkg android.permission.READ_LOGS; ")
            append("pm grant $pkg android.permission.PACKAGE_USAGE_STATS; ")
            append("appops set $pkg GET_USAGE_STATS allow; ")
            append("appops set $pkg SYSTEM_ALERT_WINDOW allow; ")
            append("appops set $pkg RUN_IN_BACKGROUND allow; ")
            append("appops set $pkg RUN_ANY_IN_BACKGROUND allow; ")
            append("dumpsys deviceidle whitelist +$pkg >/dev/null 2>&1 || true")
        }
        return exec(cmd, timeoutMs = 6_000L)?.isSuccess == true
    }

    fun buildAdbSelfGrantCommand(packageName: String): String {
        return "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS && " +
            "adb shell pm grant $packageName android.permission.READ_LOGS && " +
            "adb shell appops set $packageName GET_USAGE_STATS allow && " +
            "adb shell appops set $packageName SYSTEM_ALERT_WINDOW allow"
    }

    suspend fun rebindGoogleAssistant(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) return false
        if (!SystemProtectionHelper.hasWriteSecureSettings(appCtx) && !isShizukuGranted()) {
            return false
        }

        val googleVoiceService =
            "com.google.android.googlequicksearchbox/com.google.android.voiceinteraction.GsaVoiceInteractionService"

        // Reset from none first so HyperOS / OriginOS / ColorOS re-binds screen context properly
        putSetting(appCtx, "secure", "assistant", "none")
        putSetting(appCtx, "secure", "voice_interaction_service", "none")
        delay(350L)
        val okAssistant = putSetting(appCtx, "secure", "assistant", googleVoiceService)
        val okVoice = putSetting(appCtx, "secure", "voice_interaction_service", googleVoiceService)
        putSetting(appCtx, "secure", "assist_structure_enabled", "1")
        putSetting(appCtx, "secure", "assist_screenshot_enabled", "1")
        return okAssistant || okVoice
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:${context.packageName}")
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }

    fun openWirelessDebuggingSettings(context: Context) {
        val devIntent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(devIntent) }.isFailure) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openVoiceInputSettings(context: Context) {
        val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isFailure) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
