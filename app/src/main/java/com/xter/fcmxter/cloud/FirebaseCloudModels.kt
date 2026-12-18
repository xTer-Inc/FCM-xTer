package com.xter.fcmxter.cloud

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.xter.fcmxter.BuildConfig
import java.util.Locale

enum class AccessGateStatus {
    APPROVED,
    PENDING_APPROVAL,
    BANNED,
    DELETED
}

@Keep
@Immutable
data class AccessControlResult(
    val gateStatus: AccessGateStatus = AccessGateStatus.APPROVED,
    val reason: String = "",
    val checkedFromNetwork: Boolean = true
)

@Keep
@Immutable
data class RemoteForceUpdateConfig(
    val forceUpdate: Boolean = false,
    val minSupportedVersionCode: Long = 0L,
    val latestVersionCode: Long = 0L,
    val latestVersionName: String = "",
    val message: String = "",
    val downloadUrl: String = "",
    val apkUrlLegacy: String = "",
    val apkUrlAndroid14: String = ""
) {
    fun resolveDownloadUrl(flavor: String = BuildConfig.FLAVOR): String {
        val flavorUrl = if (flavor.equals("android14", ignoreCase = true)) {
            apkUrlAndroid14.ifBlank { apkUrlLegacy }
        } else {
            apkUrlLegacy.ifBlank { apkUrlAndroid14 }
        }
        return flavorUrl.ifBlank { downloadUrl }
    }
}

@Keep
@Immutable
data class CloudUserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = ""
)

@Keep
@Immutable
data class AppAnnouncement(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val senderName: String = "Admin",
    val createdAtMs: Long = 0L
)

@Keep
@Immutable
data class DeviceInboxMessage(
    val id: String = "",
    val text: String = "",
    val senderRole: String = "user",
    val senderName: String = "",
    val senderEmail: String = "",
    val canReply: Boolean = true,
    val createdAtMs: Long = 0L
) {
    val isFromAdmin: Boolean
        get() = senderRole.equals("admin", ignoreCase = true) ||
            senderRole.equals("owner", ignoreCase = true)
}

@Immutable
data class CloudGateUiState(
    val isSignedIn: Boolean = false,
    val isAuthChecking: Boolean = false,
    val isCheckingAccess: Boolean = false,
    val authError: String? = null,
    val accessResult: AccessControlResult = AccessControlResult(),
    val forceUpdateConfig: RemoteForceUpdateConfig? = null,
    val isCloudOffline: Boolean = false,
    val userProfile: CloudUserProfile? = null,
    val announcements: List<AppAnnouncement> = emptyList(),
    val deviceMessages: List<DeviceInboxMessage> = emptyList(),
    val unreadAnnouncementsCount: Int = 0,
    val unreadDeviceMessagesCount: Int = 0,
    val isSendingInboxMessage: Boolean = false
) {
    val totalUnreadCount: Int
        get() = unreadAnnouncementsCount + unreadDeviceMessagesCount
}

object CloudConfigParser {

    fun parseLongField(raw: Any?): Long {
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.trim().toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    fun parseBooleanField(raw: Any?): Boolean {
        return when (raw) {
            is Boolean -> raw
            is Number -> raw.toLong() != 0L
            is String -> raw.trim().lowercase(Locale.ROOT) in setOf("true", "1", "yes")
            else -> false
        }
    }

    fun parseAccessControlStatus(rawStatus: String?): AccessGateStatus {
        val normalized = rawStatus?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when (normalized) {
            "", "approved", "active" -> AccessGateStatus.APPROVED
            "banned", "blocked", "suspended" -> AccessGateStatus.BANNED
            "deleted", "removed" -> AccessGateStatus.DELETED
            "pending_approval", "pending", "waiting" -> AccessGateStatus.PENDING_APPROVAL
            else -> AccessGateStatus.PENDING_APPROVAL
        }
    }

    fun shouldForceUpdate(config: RemoteForceUpdateConfig, currentVersionCode: Long): Boolean {
        if (!config.forceUpdate) return false
        val belowLatest = config.latestVersionCode > 0L && currentVersionCode < config.latestVersionCode
        val belowMin = config.minSupportedVersionCode > 0L && currentVersionCode < config.minSupportedVersionCode
        return belowLatest || belowMin
    }
}
