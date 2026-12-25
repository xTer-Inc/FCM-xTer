package com.xter.fcmxter.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "fcm_xter_prefs")

data class UserPreferences(
    val appLanguage: String = "",
    val isVietnamese: Boolean = false,
    val isDarkTheme: Boolean = true,
    val selectedPackages: Set<String> = emptySet(),
    val autoProtectionEnabled: Boolean = false,
    val persistentNotificationEnabled: Boolean = false,
    val isPaired: Boolean = false,
    val previewDonateTab: Boolean = false,
    val xiaomiPromptCompleted: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val IS_VIETNAMESE = booleanPreferencesKey("is_vietnamese")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val SELECTED_PACKAGES = stringSetPreferencesKey("selected_packages")
        val AUTO_PROTECTION = booleanPreferencesKey("auto_protection")
        val PERSISTENT_NOTIFICATION = booleanPreferencesKey("persistent_notification")
        val IS_PAIRED = booleanPreferencesKey("is_paired")
        val PREVIEW_DONATE_TAB = booleanPreferencesKey("preview_donate_tab")
        val XIAOMI_PROMPT_COMPLETED = booleanPreferencesKey("xiaomi_prompt_completed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val lang = prefs[Keys.APP_LANGUAGE] ?: ""
        UserPreferences(
            appLanguage = lang,
            isVietnamese = lang.equals("vi", ignoreCase = true) || (lang.isEmpty() && Locale.getDefault().language.equals("vi", ignoreCase = true)),
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            selectedPackages = prefs[Keys.SELECTED_PACKAGES] ?: emptySet(),
            autoProtectionEnabled = prefs[Keys.AUTO_PROTECTION] ?: false,
            persistentNotificationEnabled = prefs[Keys.PERSISTENT_NOTIFICATION] ?: false,
            isPaired = prefs[Keys.IS_PAIRED] ?: false,
            previewDonateTab = prefs[Keys.PREVIEW_DONATE_TAB] ?: false,
            xiaomiPromptCompleted = prefs[Keys.XIAOMI_PROMPT_COMPLETED] ?: false
        )
    }

    suspend fun setAppLanguage(code: String) {
        context.dataStore.edit {
            it[Keys.APP_LANGUAGE] = code
            it[Keys.IS_VIETNAMESE] = code.equals("vi", ignoreCase = true)
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
    }

    suspend fun setSelectedPackages(packages: Set<String>) {
        context.dataStore.edit { it[Keys.SELECTED_PACKAGES] = packages }
    }

    suspend fun setAutoProtection(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PROTECTION] = enabled }
    }

    suspend fun setAutoProtectionEnabled(enabled: Boolean) = setAutoProtection(enabled)

    suspend fun setPersistentNotification(enabled: Boolean) {
        setKeepAliveEnabledSync(context, enabled)
        context.dataStore.edit { it[Keys.PERSISTENT_NOTIFICATION] = enabled }
    }

    suspend fun setPersistentNotificationEnabled(enabled: Boolean) = setPersistentNotification(enabled)

    suspend fun setIsDarkTheme(isDark: Boolean) = setDarkTheme(isDark)

    suspend fun setPaired(paired: Boolean) {
        context.dataStore.edit { it[Keys.IS_PAIRED] = paired }
    }

    suspend fun setPreviewDonateTab(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PREVIEW_DONATE_TAB] = enabled }
    }

    suspend fun setXiaomiPromptCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.XIAOMI_PROMPT_COMPLETED] = completed }
    }

    companion object {
        private const val KEEPALIVE_PREFS_NAME = "fcm_xter_keepalive_prefs"
        const val KEY_KEEP_ALIVE_ENABLED = "keep_alive_enabled"
        private const val KEY_NON_XIAOMI_WRITE_PROMPT_SHOWN = "non_xiaomi_write_prompt_shown"
        const val KEY_IS_ACCESS_BLOCKED = "isAccessBlocked"
        const val KEY_ACCESS_BLOCK_STATUS = "accessBlockStatus"

        private const val DIRECT_BOOT_PREFS_NAME = "fcm_xter_direct_boot_prefs"

        private fun directBootPrefs(context: Context): android.content.SharedPreferences {
            val appCtx = context.applicationContext ?: context
            val dpCtx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                appCtx.createDeviceProtectedStorageContext()
            } else {
                appCtx
            }
            return dpCtx.getSharedPreferences(DIRECT_BOOT_PREFS_NAME, Context.MODE_PRIVATE)
        }

        fun isKeepAliveEnabledDirectBootSafe(context: Context): Boolean {
            return runCatching {
                directBootPrefs(context).getBoolean(KEY_KEEP_ALIVE_ENABLED, false)
            }.getOrDefault(false)
        }

        fun isAccessBlockedDirectBootSafe(context: Context): Boolean {
            return runCatching {
                directBootPrefs(context).getBoolean(KEY_IS_ACCESS_BLOCKED, false)
            }.getOrDefault(false)
        }

        fun isKeepAliveEnabledSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_KEEP_ALIVE_ENABLED, false)
        }

        fun setKeepAliveEnabledSync(context: Context, enabled: Boolean) {
            runCatching {
                directBootPrefs(context).edit().putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled).commit()
            }
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_KEEP_ALIVE_ENABLED, enabled)
                .commit()
        }

        fun hasShownNonXiaomiWritePromptSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_NON_XIAOMI_WRITE_PROMPT_SHOWN, false)
        }

        fun setShownNonXiaomiWritePromptSync(context: Context, shown: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_NON_XIAOMI_WRITE_PROMPT_SHOWN, shown)
                .commit()
        }

        fun isAccessBlockedSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_ACCESS_BLOCKED, false)
        }

        fun getAccessBlockStatusSync(context: Context): String {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_ACCESS_BLOCK_STATUS, "")
                .orEmpty()
        }

        fun setAccessBlockStateSync(
            context: Context,
            isBlocked: Boolean,
            blockStatus: String
        ) {
            val normalizedStatus = if (isBlocked) {
                blockStatus.trim().ifBlank { "pending_approval" }
            } else {
                ""
            }
            runCatching {
                directBootPrefs(context).edit()
                    .putBoolean(KEY_IS_ACCESS_BLOCKED, isBlocked)
                    .putString(KEY_ACCESS_BLOCK_STATUS, normalizedStatus)
                    .commit()
            }
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IS_ACCESS_BLOCKED, isBlocked)
                .putString(KEY_ACCESS_BLOCK_STATUS, normalizedStatus)
                .commit()
        }

        fun persistedAccessGateStatus(context: Context): com.xter.fcmxter.cloud.AccessGateStatus {
            if (!isAccessBlockedSync(context)) {
                return com.xter.fcmxter.cloud.AccessGateStatus.APPROVED
            }
            return when (getAccessBlockStatusSync(context).lowercase(Locale.ROOT)) {
                "banned" -> com.xter.fcmxter.cloud.AccessGateStatus.BANNED
                "deleted" -> com.xter.fcmxter.cloud.AccessGateStatus.DELETED
                "pending_approval" -> com.xter.fcmxter.cloud.AccessGateStatus.PENDING_APPROVAL
                else -> com.xter.fcmxter.cloud.AccessGateStatus.PENDING_APPROVAL
            }
        }

        private const val KEY_LAST_READ_ANNOUNCEMENTS_MS = "last_read_announcements_ms"
        private const val KEY_LAST_READ_DEVICE_MESSAGES_MS = "last_read_device_messages_ms"

        fun getLastReadAnnouncementsMsSync(context: Context): Long {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_READ_ANNOUNCEMENTS_MS, 0L)
        }

        fun setLastReadAnnouncementsMsSync(context: Context, timestampMs: Long) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_READ_ANNOUNCEMENTS_MS, timestampMs)
                .apply()
        }

        fun getLastReadDeviceMessagesMsSync(context: Context): Long {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_READ_DEVICE_MESSAGES_MS, 0L)
        }

        fun setLastReadDeviceMessagesMsSync(context: Context, timestampMs: Long) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_READ_DEVICE_MESSAGES_MS, timestampMs)
                .apply()
        }

        private const val KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE = "last_notified_update_version_code"
        private const val KEY_NOTIFIED_ANNOUNCEMENT_IDS = "notified_announcement_ids"
        private const val KEY_NOTIFIED_ADMIN_MESSAGE_IDS = "notified_admin_message_ids"
        private const val KEY_HAS_REQUESTED_POST_NOTIFICATIONS = "has_requested_post_notifications"
        private const val MAX_TRACKED_NOTIFICATION_IDS = 200

        fun getLastNotifiedUpdateVersionCodeSync(context: Context): Long {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE, 0L)
        }

        fun setLastNotifiedUpdateVersionCodeSync(context: Context, versionCode: Long) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE, versionCode)
                .apply()
        }

        fun getNotifiedAnnouncementIdsSync(context: Context): Set<String> {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getStringSet(KEY_NOTIFIED_ANNOUNCEMENT_IDS, emptySet())
                ?.toSet()
                .orEmpty()
        }

        fun addNotifiedAnnouncementIdsSync(context: Context, newIds: Collection<String>) {
            val clean = newIds.filter { it.isNotBlank() }
            if (clean.isEmpty()) return
            val prefs = context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
            val merged = LinkedHashSet<String>()
            prefs.getStringSet(KEY_NOTIFIED_ANNOUNCEMENT_IDS, emptySet())?.let { merged.addAll(it) }
            merged.addAll(clean)
            val trimmed = if (merged.size > MAX_TRACKED_NOTIFICATION_IDS) {
                merged.toList().takeLast(MAX_TRACKED_NOTIFICATION_IDS).toSet()
            } else {
                merged
            }
            prefs.edit().putStringSet(KEY_NOTIFIED_ANNOUNCEMENT_IDS, trimmed).apply()
        }

        fun getNotifiedAdminMessageIdsSync(context: Context): Set<String> {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getStringSet(KEY_NOTIFIED_ADMIN_MESSAGE_IDS, emptySet())
                ?.toSet()
                .orEmpty()
        }

        fun addNotifiedAdminMessageIdsSync(context: Context, newIds: Collection<String>) {
            val clean = newIds.filter { it.isNotBlank() }
            if (clean.isEmpty()) return
            val prefs = context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
            val merged = LinkedHashSet<String>()
            prefs.getStringSet(KEY_NOTIFIED_ADMIN_MESSAGE_IDS, emptySet())?.let { merged.addAll(it) }
            merged.addAll(clean)
            val trimmed = if (merged.size > MAX_TRACKED_NOTIFICATION_IDS) {
                merged.toList().takeLast(MAX_TRACKED_NOTIFICATION_IDS).toSet()
            } else {
                merged
            }
            prefs.edit().putStringSet(KEY_NOTIFIED_ADMIN_MESSAGE_IDS, trimmed).apply()
        }

        fun hasRequestedPostNotificationsSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_HAS_REQUESTED_POST_NOTIFICATIONS, false)
        }

        fun setRequestedPostNotificationsSync(context: Context, requested: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_HAS_REQUESTED_POST_NOTIFICATIONS, requested)
                .apply()
        }

        // --- Optional Foreground-App Reversible USB Debug Shield ---
        private const val KEY_USB_DEBUG_SHIELD_ENABLED = "usb_debug_shield_enabled"
        private const val KEY_USB_DEBUG_SHIELD_PACKAGES = "usb_debug_shield_packages"
        private const val KEY_USB_DEBUG_SHIELD_ACTIVE = "usb_debug_shield_active"
        private const val KEY_USB_DEBUG_SAVED_ADB = "usb_debug_saved_adb_enabled"
        private const val KEY_USB_DEBUG_SAVED_DEV = "usb_debug_saved_dev_settings_enabled"

        fun isUsbDebugShieldEnabledSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_USB_DEBUG_SHIELD_ENABLED, false)
        }

        fun setUsbDebugShieldEnabledSync(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_USB_DEBUG_SHIELD_ENABLED, enabled)
                .commit()
        }

        fun getUsbDebugShieldPackagesSync(context: Context): Set<String> {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getStringSet(KEY_USB_DEBUG_SHIELD_PACKAGES, emptySet())
                ?.toSet()
                .orEmpty()
        }

        fun setUsbDebugShieldPackagesSync(context: Context, packages: Set<String>) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_USB_DEBUG_SHIELD_PACKAGES, packages.toSet())
                .commit()
        }

        fun isUsbDebugCurrentlyShieldedSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_USB_DEBUG_SHIELD_ACTIVE, false)
        }

        fun getSavedAdbEnabledSync(context: Context): Int {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_USB_DEBUG_SAVED_ADB, 0)
        }

        fun getSavedDevSettingsEnabledSync(context: Context): Int {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_USB_DEBUG_SAVED_DEV, 0)
        }

        fun saveUsbDebugShieldSnapshotSync(
            context: Context,
            isShielded: Boolean,
            savedAdb: Int,
            savedDev: Int
        ) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_USB_DEBUG_SHIELD_ACTIVE, isShielded)
                .putInt(KEY_USB_DEBUG_SAVED_ADB, savedAdb)
                .putInt(KEY_USB_DEBUG_SAVED_DEV, savedDev)
                .commit()
        }

        fun clearUsbDebugShieldSnapshotSync(context: Context) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_USB_DEBUG_SHIELD_ACTIVE, false)
                .putInt(KEY_USB_DEBUG_SAVED_ADB, 0)
                .putInt(KEY_USB_DEBUG_SAVED_DEV, 0)
                .commit()
        }

        // --- Optional Per-App Force Dark Mode Tracking ---
        private const val KEY_FORCE_DARK_PER_APP_ENABLED = "force_dark_per_app_enabled"
        private const val KEY_FORCE_DARK_ACTIVE = "force_dark_active"
        private const val KEY_FORCE_DARK_SAVED_VALUE = "force_dark_saved_value"

        fun isForceDarkPerAppEnabledSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_FORCE_DARK_PER_APP_ENABLED, false)
        }

        fun setForceDarkPerAppEnabledSync(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_FORCE_DARK_PER_APP_ENABLED, enabled)
                .commit()
        }

        fun isForceDarkActiveSync(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_FORCE_DARK_ACTIVE, false)
        }

        fun getSavedForceDarkValueSync(context: Context): String {
            return context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_FORCE_DARK_SAVED_VALUE, "")
                .orEmpty()
        }

        fun saveForceDarkSnapshotSync(context: Context, active: Boolean, savedValue: String) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_FORCE_DARK_ACTIVE, active)
                .putString(KEY_FORCE_DARK_SAVED_VALUE, savedValue)
                .commit()
        }

        // --- Gemini & Assistant Customization Flags (Direct Boot safe mirrors) ---
        private const val KEY_CIRCLE_TO_SEARCH = "gemini_circle_to_search"
        private const val KEY_CORNER_SWIPE = "gemini_corner_swipe"
        private const val KEY_CORNER_OVERLAY_BAR = "gemini_corner_overlay_bar"
        private const val KEY_ASSISTANT_AUTO_REBIND = "gemini_assistant_auto_rebind"
        private const val KEY_POWER_BUTTON_GEMINI = "gemini_power_button_override"

        fun isCircleToSearchEnabledSync(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_CIRCLE_TO_SEARCH, false)

        fun setCircleToSearchEnabledSync(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CIRCLE_TO_SEARCH, enabled)
                .commit()
        }

        fun isCornerSwipeEnabledSync(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_CORNER_SWIPE, false)

        fun setCornerSwipeEnabledSync(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CORNER_SWIPE, enabled)
                .commit()
        }

        fun isCornerOverlayBarEnabledSync(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_CORNER_OVERLAY_BAR, false)

        fun setCornerOverlayBarEnabledSync(context: Context, enabled: Boolean) {
            runCatching {
                directBootPrefs(context).edit().putBoolean(KEY_CORNER_OVERLAY_BAR, enabled).commit()
            }
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_CORNER_OVERLAY_BAR, enabled)
                .commit()
        }

        fun isAssistantAutoRebindEnabledSync(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_ASSISTANT_AUTO_REBIND, false)

        fun isAssistantAutoRebindDirectBootSafe(context: Context): Boolean =
            runCatching {
                directBootPrefs(context).getBoolean(KEY_ASSISTANT_AUTO_REBIND, false)
            }.getOrDefault(false)

        fun setAssistantAutoRebindEnabledSync(context: Context, enabled: Boolean) {
            runCatching {
                directBootPrefs(context).edit().putBoolean(KEY_ASSISTANT_AUTO_REBIND, enabled).commit()
            }
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ASSISTANT_AUTO_REBIND, enabled)
                .commit()
        }

        fun isPowerButtonGeminiEnabledSync(context: Context): Boolean =
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_POWER_BUTTON_GEMINI, false)

        fun setPowerButtonGeminiEnabledSync(context: Context, enabled: Boolean) {
            runCatching {
                directBootPrefs(context).edit().putBoolean(KEY_POWER_BUTTON_GEMINI, enabled).commit()
            }
            context.applicationContext
                .getSharedPreferences(KEEPALIVE_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_POWER_BUTTON_GEMINI, enabled)
                .commit()
        }

        fun isAnyBackgroundGuardNeededSync(context: Context): Boolean {
            return isKeepAliveEnabledSync(context) ||
                isUsbDebugShieldEnabledSync(context) ||
                isForceDarkPerAppEnabledSync(context) ||
                isAssistantAutoRebindEnabledSync(context) ||
                isCornerOverlayBarEnabledSync(context) ||
                isPowerButtonGeminiEnabledSync(context)
        }
    }
}
