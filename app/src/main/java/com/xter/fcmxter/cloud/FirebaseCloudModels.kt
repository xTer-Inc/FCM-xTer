package com.xter.fcmxter.cloud

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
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
    val downloadUrl: String = ""
)

@Keep
@Immutable
data class CloudUserProfile(
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = ""
)

@Immutable
data class CloudGateUiState(
    val isSignedIn: Boolean = false,
    val isAuthChecking: Boolean = false,
    val isCheckingAccess: Boolean = false,
    val authError: String? = null,
    val accessResult: AccessControlResult = AccessControlResult(),
    val forceUpdateConfig: RemoteForceUpdateConfig? = null,
    val isCloudOffline: Boolean = false,
    val userProfile: CloudUserProfile? = null
)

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
        return config.forceUpdate &&
            config.minSupportedVersionCode > 0L &&
            currentVersionCode < config.minSupportedVersionCode
    }
}
