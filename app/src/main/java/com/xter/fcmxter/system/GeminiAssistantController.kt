package com.xter.fcmxter.system

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Coordinates Gemini & Circle to Search triggers, overlay checks, and OEM settings
 * shortcuts across HyperOS/MIUI, OriginOS/FuntouchOS, and ColorOS/RealmeUI.
 * Zero Shizuku / ADB / privileged shell dependencies.
 */
object GeminiAssistantController {

    private const val GOOGLE_PKG = "com.google.android.googlequicksearchbox"
    private const val GEMINI_PKG = "com.google.android.apps.bard"

    fun hasOverlayPermission(context: Context): Boolean =
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)

    fun openOverlaySettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                true
            }.getOrDefault(false)
        }
    }

    /**
     * Read-only snapshot of Android's default digital assistant / voice interaction bindings.
     */
    data class GeminiContextHealth(
        val isActive: Boolean,
        val rawAssistant: String,
        val rawVoiceService: String
    )

    /**
     * Checks whether Gemini / Google screen context is currently bound as the active
     * digital assistant via read-only Settings.Secure inspection (no Shizuku / ADB /
     * WRITE_SECURE_SETTINGS required).
     */
    fun checkGeminiScreenContextHealth(context: Context): GeminiContextHealth {
        val resolver = context.contentResolver
        val rawAssistant = runCatching {
            Settings.Secure.getString(resolver, "assistant").orEmpty()
        }.getOrDefault("")
        val rawVoice = runCatching {
            Settings.Secure.getString(resolver, "voice_interaction_service").orEmpty()
        }.getOrDefault("")
        val active = rawAssistant.contains(GOOGLE_PKG, ignoreCase = true) ||
            rawVoice.contains(GOOGLE_PKG, ignoreCase = true)
        return GeminiContextHealth(
            isActive = active,
            rawAssistant = rawAssistant,
            rawVoiceService = rawVoice
        )
    }

    /**
     * Opens Voice Input / Default Digital Assistant settings so China ROM users
     * can switch Default Assistant from "None" to "Google" for Gemini screen context.
     */
    fun openVoiceInputSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) {
                return true
            }
        }
        return false
    }

    fun launchGemini(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        val pm = appCtx.packageManager

        val candidates = listOfNotNull(
            pm.getLaunchIntentForPackage(GEMINI_PKG),
            Intent("android.intent.action.VOICE_COMMAND").takeIf { it.resolveActivity(pm) != null },
            Intent(Intent.ACTION_ASSIST).takeIf { it.resolveActivity(pm) != null },
            pm.getLaunchIntentForPackage(GOOGLE_PKG)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            if (runCatching { appCtx.startActivity(intent) }.isSuccess) {
                return true
            }
        }
        return false
    }

    fun triggerCircleToSearch(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        val intents = listOf(
            Intent().apply {
                component = ComponentName(
                    GOOGLE_PKG,
                    "com.google.android.apps.search.omnient.host.OmniEntrypointActivity"
                )
            },
            Intent("android.intent.action.SEARCH_LONG_PRESS").apply {
                setPackage(GOOGLE_PKG)
            },
            Intent(Intent.ACTION_ASSIST).apply {
                setPackage(GOOGLE_PKG)
            },
            Intent("android.intent.action.VOICE_COMMAND")
        )
        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { appCtx.startActivity(intent) }.isSuccess) {
                return true
            }
        }
        return launchGemini(appCtx)
    }

    fun openOemNavigationGestureSettings(context: Context) {
        val rom = ChineseRomEngine.detectRomProfile().romType
        val intents = when (rom) {
            ChineseRomType.HYPEROS_MIUI -> listOf(
                Intent().setComponent(
                    ComponentName("com.android.settings", "com.android.settings.Settings\$NavigationModeSettingsActivity")
                ),
                Intent().setComponent(
                    ComponentName("com.miui.home", "com.miui.home.settings.MiuiHomeSettingActivity")
                )
            )
            ChineseRomType.ORIGINOS_FUNTOUCH -> listOf(
                Intent("com.vivo.settings.ACTION_NAVIGATION_GESTURE"),
                Intent().setComponent(
                    ComponentName("com.android.settings", "com.vivo.settings.navigation.NavigationActivity")
                )
            )
            ChineseRomType.COLOROS_REALME -> listOf(
                Intent("com.oplus.settings.NAVIGATION_BAR_SETTINGS"),
                Intent().setComponent(
                    ComponentName("com.android.settings", "com.oplus.settings.OplusSubSettings")
                )
            )
            ChineseRomType.GENERIC_ANDROID -> emptyList()
        } + listOf(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )

        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { context.startActivity(intent) }.isSuccess) return
        }
    }

    fun requestAddQuickSettingsTile(
        context: Context,
        tileServiceClass: Class<*>,
        label: String,
        iconResId: Int
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return runCatching {
            val sbm = context.getSystemService(StatusBarManager::class.java)
                ?: return@runCatching false
            sbm.requestAddTileService(
                ComponentName(context, tileServiceClass),
                label,
                Icon.createWithResource(context, iconResId),
                context.mainExecutor
            ) {}
            true
        }.getOrDefault(false)
    }
}
