package com.xter.fcmxter.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.xter.fcmxter.data.PreferencesRepository

/**
 * Coordinates Gemini & Circle to Search triggers, settings flags, and OEM shortcuts
 * across HyperOS/MIUI, OriginOS/FuntouchOS, and ColorOS/RealmeUI.
 */
object GeminiAssistantController {

    private const val GOOGLE_PKG = "com.google.android.googlequicksearchbox"
    private const val GEMINI_PKG = "com.google.android.apps.bard"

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
        // 1. Try Shizuku/system Circle to Search invocation first
        if (ShizukuShellHelper.isShizukuGranted()) {
            val res = ShizukuShellHelper.exec(
                "cmd voiceinteraction show-session || " +
                    "am start -a android.intent.action.SEARCH_LONG_PRESS -n $GOOGLE_PKG/com.google.android.apps.search.omnient.host.OmniEntrypointActivity"
            )
            if (res?.isSuccess == true) return true
        }

        // 2. Try direct Google Circle to Search / Assist intents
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

    fun applyCircleToSearchSetting(context: Context, enabled: Boolean): Boolean {
        val appCtx = context.applicationContext ?: context
        val flag = if (enabled) "1" else "0"
        val ok1 = ShizukuShellHelper.putSetting(appCtx, "secure", "search_press_hold_nav_handle_enabled", flag)
        val ok2 = ShizukuShellHelper.putSetting(appCtx, "secure", "circle_to_search", flag)
        val rom = ChineseRomEngine.detectRomProfile().romType
        val okOem = when (rom) {
            ChineseRomType.HYPEROS_MIUI -> {
                ShizukuShellHelper.putSetting(appCtx, "secure", "long_press_home_key_search", flag) ||
                    ShizukuShellHelper.putSetting(appCtx, "system", "long_press_home_key", if (enabled) "voice_assist" else "none")
            }
            ChineseRomType.ORIGINOS_FUNTOUCH -> {
                ShizukuShellHelper.putSetting(appCtx, "secure", "nav_handle_long_press_enabled", flag)
            }
            ChineseRomType.COLOROS_REALME -> {
                ShizukuShellHelper.putSetting(appCtx, "secure", "oplus_circle_to_search_enabled", flag)
            }
            ChineseRomType.GENERIC_ANDROID -> true
        }
        PreferencesRepository.setCircleToSearchEnabledSync(appCtx, enabled)
        return ok1 || ok2 || okOem
    }

    fun applyCornerSwipeSetting(context: Context, enabled: Boolean): Boolean {
        val appCtx = context.applicationContext ?: context
        val flag = if (enabled) "1" else "0"
        val ok1 = ShizukuShellHelper.putSetting(appCtx, "secure", "assist_touch_gesture_enabled", flag)
        val ok2 = ShizukuShellHelper.putSetting(appCtx, "secure", "assist_gesture_enabled", flag)
        val ok3 = ShizukuShellHelper.putSetting(appCtx, "secure", "assist_long_press_home_enabled", flag)
        PreferencesRepository.setCornerSwipeEnabledSync(appCtx, enabled)
        return ok1 || ok2 || ok3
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

    fun openOemPowerButtonSettings(context: Context) {
        val rom = ChineseRomEngine.detectRomProfile().romType
        val intents = when (rom) {
            ChineseRomType.HYPEROS_MIUI -> listOf(
                Intent().setComponent(
                    ComponentName("com.android.settings", "com.android.settings.Settings\$PowerMenuSettingsActivity")
                ),
                Intent().setComponent(
                    ComponentName("com.miui.voiceassist", "com.xiaomi.voiceassistant.settings.SettingsActivity")
                )
            )
            ChineseRomType.ORIGINOS_FUNTOUCH -> listOf(
                Intent("com.vivo.settings.ACTION_POWER_BUTTON")
            )
            ChineseRomType.COLOROS_REALME -> listOf(
                Intent("com.oplus.settings.POWER_BUTTON_SETTINGS")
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

    fun isAssistantGoogle(context: Context): Boolean {
        val assistant = ShizukuShellHelper.getSetting(context, "secure", "assistant")
        val voiceService = ShizukuShellHelper.getSetting(context, "secure", "voice_interaction_service")
        return assistant.contains(GOOGLE_PKG, ignoreCase = true) ||
            assistant.contains(GEMINI_PKG, ignoreCase = true) ||
            voiceService.contains(GOOGLE_PKG, ignoreCase = true)
    }

    fun getCurrentAssistantValue(context: Context): String {
        val assistant = ShizukuShellHelper.getSetting(context, "secure", "assistant")
        val voice = ShizukuShellHelper.getSetting(context, "secure", "voice_interaction_service")
        return when {
            assistant.isNotBlank() && assistant != "none" -> assistant
            voice.isNotBlank() && voice != "none" -> voice
            else -> "none"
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
            val sbm = context.getSystemService(android.app.StatusBarManager::class.java)
                ?: return@runCatching false
            sbm.requestAddTileService(
                ComponentName(context, tileServiceClass),
                label,
                android.graphics.drawable.Icon.createWithResource(context, iconResId),
                context.mainExecutor
            ) {}
            true
        }.getOrDefault(false)
    }
}
