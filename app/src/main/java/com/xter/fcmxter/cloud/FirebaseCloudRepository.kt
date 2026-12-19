package com.xter.fcmxter.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.auth.api.signin.GoogleSignInStatusCodes
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.data.PreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

tailrec fun Context?.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) {
            @Suppress("UNCHECKED_CAST")
            continuation.resume(task.result as T)
        } else {
            val ex = task.exception ?: IllegalStateException("Firebase task failed without exception")
            continuation.resumeWithException(ex)
        }
    }
}

object FirebaseCloudRepository {

    const val TAG_AUTH = "FCMxTerAuth"
    private const val TAG_FIRESTORE_ERR = "FirestoreError"
    private const val COLLECTION_DEVICES = "devices"
    private const val COLLECTION_ACCESS_CONTROL = "access_control"
    private const val COLLECTION_APP_CONFIG = "app_config"
    private const val COLLECTION_ANNOUNCEMENTS = "announcements_app"
    private const val COLLECTION_DEVICE_MESSAGES = "device_messages"
    private const val SUBCOLLECTION_MESSAGES = "messages"
    private const val DOC_UPDATE = "update"

    private const val FALLBACK_FIREBASE_APP_ID = "1:745049869859:android:e97f751f88d6fafc5feb96"
    private const val FALLBACK_FIREBASE_API_KEY = "AIzaSyDQZDSp7tjkYyPJc08Pe3abthkxA45d2Ew"
    private const val FALLBACK_FIREBASE_PROJECT_ID = "fcm-xter-cloud"
    private const val FALLBACK_FIREBASE_STORAGE_BUCKET = "fcm-xter-cloud.firebasestorage.app"
    private const val FALLBACK_FIREBASE_GCM_SENDER_ID = "745049869859"
    const val FALLBACK_WEB_CLIENT_ID = "745049869859-kidc8d0qmhks9ivs2j67gq5o0qi5jml0.apps.googleusercontent.com"

    @Volatile
    private var cachedAppContext: Context? = null

    fun ensureFirebaseInitialized(context: Context? = cachedAppContext): FirebaseApp? {
        val ctx = (context ?: cachedAppContext)?.applicationContext
        if (ctx == null) {
            return runCatching { FirebaseApp.getInstance() }.getOrNull()
        }
        cachedAppContext = ctx

        val existingApps = runCatching { FirebaseApp.getApps(ctx) }.getOrNull().orEmpty()
        if (existingApps.isNotEmpty()) {
            return existingApps.firstOrNull()
        }

        val defaultInit = runCatching { FirebaseApp.initializeApp(ctx) }.getOrNull()
        if (defaultInit != null) {
            Log.i(TAG_AUTH, "[FirebaseInit] Initialized via FirebaseApp.initializeApp(context)")
            return defaultInit
        }

        return runCatching {
            val options = FirebaseOptions.Builder()
                .setApplicationId(FALLBACK_FIREBASE_APP_ID)
                .setApiKey(FALLBACK_FIREBASE_API_KEY)
                .setProjectId(FALLBACK_FIREBASE_PROJECT_ID)
                .setStorageBucket(FALLBACK_FIREBASE_STORAGE_BUCKET)
                .setGcmSenderId(FALLBACK_FIREBASE_GCM_SENDER_ID)
                .build()
            val app = FirebaseApp.initializeApp(ctx, options)
            Log.i(TAG_AUTH, "[FirebaseInit] Initialized via explicit FirebaseOptions fallback")
            app
        }.onFailure { err ->
            logAuthError("FirebaseInitFallback", err)
        }.getOrNull()
    }

    fun currentUser(context: Context? = cachedAppContext): FirebaseUser? =
        getAuthOrNull(context)?.currentUser

    fun getCurrentProfile(context: Context? = cachedAppContext): CloudUserProfile? {
        val user = currentUser(context) ?: return null
        return CloudUserProfile(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty().ifBlank { user.email?.substringBefore('@').orEmpty() },
            photoUrl = user.photoUrl?.toString().orEmpty()
        )
    }

    fun getAuthOrNull(context: Context? = cachedAppContext): FirebaseAuth? {
        val app = ensureFirebaseInitialized(context)
        return runCatching {
            if (app != null) FirebaseAuth.getInstance(app) else FirebaseAuth.getInstance()
        }.onFailure { err ->
            logAuthError("GetFirebaseAuth", err)
        }.getOrNull()
    }

    private fun getDbOrNull(context: Context? = cachedAppContext): FirebaseFirestore? {
        val app = ensureFirebaseInitialized(context)
        return runCatching {
            if (app != null) FirebaseFirestore.getInstance(app) else FirebaseFirestore.getInstance()
        }.onFailure { err ->
            logAuthError("GetFirebaseFirestore", err)
        }.getOrNull()
    }

    fun resolveWebClientId(context: Context): String {
        return runCatching { context.getString(R.string.default_web_client_id).trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: FALLBACK_WEB_CLIENT_ID
    }

    fun logAuthError(stage: String, throwable: Throwable, statusCode: Int? = null) {
        Log.e(
            TAG_AUTH,
            "[$stage] class=${throwable.javaClass.name}, statusCode=${statusCode ?: "N/A"}, msg=${throwable.message}",
            throwable
        )
    }

    fun formatGoogleSignInError(
        statusCode: Int? = null,
        exceptionClass: String,
        exceptionType: String? = null,
        rawMessage: String? = null
    ): String {
        val cleanMsg = rawMessage?.trim().orEmpty()
        val isDeveloperError = statusCode == CommonStatusCodes.DEVELOPER_ERROR ||
            cleanMsg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
            cleanMsg.contains("statusCode: 10", ignoreCase = true) ||
            cleanMsg.contains("[10]", ignoreCase = true) ||
            cleanMsg.contains("10:", ignoreCase = true) ||
            cleanMsg.contains("28444", ignoreCase = true) ||
            cleanMsg.contains("Caller not registered", ignoreCase = true) ||
            cleanMsg.contains("SHA-1", ignoreCase = true)

        val statusLabel = when (statusCode) {
            null -> null
            10 -> "10 (DEVELOPER_ERROR)"
            12500 -> "12500 (SIGN_IN_FAILED)"
            12501 -> "12501 (SIGN_IN_CANCELLED)"
            12502 -> "12502 (SIGN_IN_CURRENTLY_IN_PROGRESS)"
            CommonStatusCodes.CANCELED -> "16 (CANCELED)"
            CommonStatusCodes.NETWORK_ERROR -> "7 (NETWORK_ERROR)"
            CommonStatusCodes.INTERNAL_ERROR -> "8 (INTERNAL_ERROR)"
            else -> "$statusCode (${GoogleSignInStatusCodes.getStatusCodeString(statusCode)})"
        }

        return buildString {
            if (statusLabel != null) {
                append("Mã lỗi $statusLabel")
            } else if (!exceptionType.isNullOrBlank()) {
                append("$exceptionClass ($exceptionType)")
            } else {
                append(exceptionClass)
            }
            if (cleanMsg.isNotBlank()) {
                append(": ")
                append(cleanMsg)
            }
            if (isDeveloperError) {
                append("\n• Lỗi SHA-1 chưa được thêm vào Firebase Console")
            }
        }
    }

    @Suppress("DEPRECATION")
    fun buildLegacyGoogleSignInClient(context: Context) = run {
        val webClientId = resolveWebClientId(context)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    sealed class CredentialSignInOutcome {
        data class Success(val user: FirebaseUser) : CredentialSignInOutcome()
        data class NeedsLegacyFallback(val cause: Throwable) : CredentialSignInOutcome()
        data class Error(val message: String, val cause: Throwable? = null) : CredentialSignInOutcome()
    }

    suspend fun signInInteractiveWithCredentialManager(context: Context): CredentialSignInOutcome {
        ensureFirebaseInitialized(context)
        val activity = context.findHostActivity() ?: run {
            val err = IllegalStateException("Missing Activity context")
            logAuthError("HostActivity", err)
            return CredentialSignInOutcome.Error(
                formatGoogleSignInError(exceptionClass = "MissingActivity", rawMessage = err.message),
                err
            )
        }
        val clientId = resolveWebClientId(context)

        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            Log.i(TAG_AUTH, "[CredentialManager] Launching interactive Google Sign-In request")
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authRes = signInFirebaseWithGoogleIdToken(idToken, context)
                authRes.fold(
                    onSuccess = { user ->
                        Log.i(TAG_AUTH, "[CredentialManager] Firebase Auth succeeded for uid=${user.uid}")
                        CredentialSignInOutcome.Success(user)
                    },
                    onFailure = { err ->
                        logAuthError("FirebaseAuth", err)
                        CredentialSignInOutcome.Error(
                            formatGoogleSignInError(
                                exceptionClass = err.javaClass.simpleName,
                                rawMessage = err.localizedMessage ?: err.message
                            ),
                            err
                        )
                    }
                )
            } else {
                val err = IllegalStateException("Unexpected credential type: ${cred.type}")
                logAuthError("CredentialType", err)
                CredentialSignInOutcome.Error(
                    formatGoogleSignInError(
                        exceptionClass = "UnexpectedCredentialType",
                        rawMessage = err.message
                    ),
                    err
                )
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(
                TAG_AUTH,
                "[CredentialManagerCancelled] class=${e.javaClass.name}, type=${e.type}, msg=${e.message}",
                e
            )
            CredentialSignInOutcome.Error(
                formatGoogleSignInError(
                    statusCode = 12501,
                    exceptionClass = e.javaClass.simpleName,
                    exceptionType = e.type,
                    rawMessage = e.message ?: "Cancelled or dismissed by Play Services"
                ),
                e
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w(
                TAG_AUTH,
                "[CredentialManagerProviderMissing] class=${e.javaClass.name}, type=${e.type}, msg=${e.message}",
                e
            )
            CredentialSignInOutcome.NeedsLegacyFallback(e)
        } catch (e: GetCredentialUnsupportedException) {
            Log.w(
                TAG_AUTH,
                "[CredentialManagerUnsupported] class=${e.javaClass.name}, type=${e.type}, msg=${e.message}",
                e
            )
            CredentialSignInOutcome.NeedsLegacyFallback(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            Log.e(
                TAG_AUTH,
                "[CredentialManagerException] class=${e.javaClass.name}, type=${e.type}, msg=${e.message}",
                e
            )
            CredentialSignInOutcome.Error(
                formatGoogleSignInError(
                    exceptionClass = e.javaClass.simpleName,
                    exceptionType = e.type,
                    rawMessage = e.localizedMessage ?: e.message
                ),
                e
            )
        } catch (e: Exception) {
            logAuthError("CredentialManagerUnexpected", e)
            CredentialSignInOutcome.Error(
                formatGoogleSignInError(
                    exceptionClass = e.javaClass.simpleName,
                    rawMessage = e.localizedMessage ?: e.message
                ),
                e
            )
        }
    }

    suspend fun signInFirebaseWithGoogleIdToken(
        idToken: String,
        context: Context? = cachedAppContext
    ): Result<FirebaseUser> {
        return try {
            val auth = getAuthOrNull(context)
                ?: return Result.failure(IllegalStateException("FirebaseAuth not initialized"))
            val result = auth.signInWithCredential(
                GoogleAuthProvider.getCredential(idToken, null)
            ).awaitResult()
            val user = result.user ?: auth.currentUser
                ?: return Result.failure(IllegalStateException("No Firebase user returned"))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logAuthError("FirebaseSignInWithCredential", e)
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun signOut(context: Context, deviceId: String) {
        ensureFirebaseInitialized(context)
        withContext(NonCancellable) {
            val user = currentUser(context)
            val db = getDbOrNull(context)
            if (user != null && db != null && deviceId.isNotBlank()) {
                val path = "$COLLECTION_DEVICES/$deviceId"
                withTimeoutOrNull(2500L) {
                    try {
                        db.collection(COLLECTION_DEVICES).document(deviceId)
                            .set(
                                mapOf(
                                    "isActive" to false,
                                    "lastSeenAt" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                            .awaitResult()
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.UPDATE, path)
                    }
                }
            }
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG_AUTH, "Failed to clear credential state: ${e.message}")
            }
            runCatching {
                buildLegacyGoogleSignInClient(context).signOut().awaitResult()
            }
            runCatching {
                getAuthOrNull(context)?.signOut()
            }
        }
    }

    suspend fun syncDeviceProfile(
        specs: DeviceHardwareSpecs,
        romType: String,
        fcmStatus: String,
        gateStatus: AccessGateStatus
    ): Result<Unit> {
        val user = currentUser()
            ?: return Result.failure(IllegalStateException("User must be signed in with Google before syncing."))
        val db = getDbOrNull()
            ?: return Result.failure(IllegalStateException("Firestore not initialized"))

        val deviceId = specs.deviceId
        if (deviceId.isBlank()) {
            return Result.failure(IllegalStateException("Blank deviceId"))
        }
        val path = "$COLLECTION_DEVICES/$deviceId"
        val statusValue = when (gateStatus) {
            AccessGateStatus.BANNED -> "banned"
            AccessGateStatus.DELETED, AccessGateStatus.PENDING_APPROVAL -> "pending_approval"
            AccessGateStatus.APPROVED -> "active"
        }

        val payload = hashMapOf<String, Any>(
            "deviceId" to deviceId,
            "uid" to user.uid,
            "email" to user.email.orEmpty(),
            "displayName" to user.displayName.orEmpty().ifBlank { user.email?.substringBefore('@').orEmpty() },
            "photoUrl" to (user.photoUrl?.toString().orEmpty()),
            "isActive" to true,
            "lastSeenAt" to FieldValue.serverTimestamp(),
            "status" to statusValue,
            "appVersionName" to BuildConfig.VERSION_NAME,
            "appVersionCode" to BuildConfig.VERSION_CODE,
            "romType" to romType,
            "romFullVersion" to specs.romFullVersion,
            "fcmStatus" to fcmStatus,
            "manufacturer" to specs.manufacturer,
            "brand" to specs.brand,
            "model" to specs.model,
            "deviceDisplayName" to specs.deviceDisplayName,
            "deviceRegionModel" to specs.deviceRegionModel,
            "androidVersion" to specs.androidVersion,
            "sdkInt" to specs.sdkInt,
            "securityPatch" to specs.securityPatch,
            "buildId" to specs.buildId,
            "kernelVersion" to specs.kernelVersion,
            "soc" to specs.soc,
            "cpuCores" to specs.cpuCores,
            "supportedAbis" to specs.supportedAbis,
            "ramUsedMb" to specs.ramUsedMb,
            "ramTotalMb" to specs.ramTotalMb,
            "storageFreeGb" to specs.storageFreeGb,
            "storageTotalGb" to specs.storageTotalGb,
            "screenResolution" to specs.screenResolution,
            "screenDensityDpi" to specs.screenDensityDpi,
            "refreshRateHz" to specs.refreshRateHz,
            "supportedRefreshRates" to specs.supportedRefreshRates,
            "batteryPercent" to specs.batteryPercent,
            "batteryCharging" to specs.batteryCharging,
            "batteryTempC" to specs.batteryTempC,
            "batteryVoltageMv" to specs.batteryVoltageMv,
            "batteryTech" to specs.batteryTech,
            "locationText" to specs.locationText
        )
        if (specs.locationLat != null && specs.locationLng != null) {
            payload["location"] = mapOf(
                "lat" to specs.locationLat,
                "lng" to specs.locationLng,
                "address" to specs.locationAddress,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }

        return try {
            db.collection(COLLECTION_DEVICES)
                .document(deviceId)
                .set(payload, SetOptions.merge())
                .awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun persistAccessState(
        context: Context?,
        result: AccessControlResult,
        isFromCache: Boolean
    ) {
        val ctx = (context ?: cachedAppContext)?.applicationContext ?: return
        val status = result.gateStatus
        if (status != AccessGateStatus.APPROVED) {
            val blockStatusString = when (status) {
                AccessGateStatus.BANNED -> "banned"
                AccessGateStatus.DELETED -> "deleted"
                AccessGateStatus.PENDING_APPROVAL -> "pending_approval"
                AccessGateStatus.APPROVED -> ""
            }
            PreferencesRepository.setAccessBlockStateSync(
                context = ctx,
                isBlocked = true,
                blockStatus = blockStatusString
            )
            ProtectionFreezeManager.freezeAll(ctx)
        } else if (!isFromCache) {
            PreferencesRepository.setAccessBlockStateSync(
                context = ctx,
                isBlocked = false,
                blockStatus = ""
            )
        }
    }

    suspend fun checkAccessControl(specs: DeviceHardwareSpecs): Result<AccessControlResult> {
        val deviceId = specs.deviceId
        val user = currentUser()
            ?: return Result.failure(IllegalStateException("User not signed in"))
        if (user.uid.isBlank() || deviceId.isBlank()) {
            return Result.failure(IllegalStateException("Invalid uid or deviceId"))
        }
        val db = getDbOrNull()
            ?: return Result.failure(IllegalStateException("Firestore not initialized"))

        val path = "$COLLECTION_ACCESS_CONTROL/$deviceId"
        return try {
            val doc = db.collection(COLLECTION_ACCESS_CONTROL)
                .document(deviceId)
                .get(Source.SERVER)
                .awaitResult()

            if (!doc.exists()) {
                val pendingPayload = hashMapOf<String, Any>(
                    "status" to "pending_approval",
                    "email" to user.email.orEmpty(),
                    "displayName" to user.displayName.orEmpty().ifBlank { user.email?.substringBefore('@').orEmpty() },
                    "uid" to user.uid,
                    "deviceId" to deviceId,
                    "deviceModel" to specs.model,
                    "deviceDisplayName" to specs.deviceDisplayName,
                    "deviceRegionModel" to specs.deviceRegionModel,
                    "requestedAt" to FieldValue.serverTimestamp()
                )
                runCatching {
                    db.collection(COLLECTION_ACCESS_CONTROL)
                        .document(deviceId)
                        .set(pendingPayload, SetOptions.merge())
                        .awaitResult()
                }.onFailure { err ->
                    handleFirestoreError(err, OperationType.WRITE, path)
                }

                val pendingResult = AccessControlResult(
                    gateStatus = AccessGateStatus.PENDING_APPROVAL,
                    reason = "",
                    checkedFromNetwork = true
                )
                persistAccessState(cachedAppContext, pendingResult, isFromCache = false)
                Result.success(pendingResult)
            } else {
                val rawStatus = doc.getString("status")
                val reason = doc.getString("reason").orEmpty()
                val parsedStatus = CloudConfigParser.parseAccessControlStatus(rawStatus)

                // Keep device identity fields up-to-date on access_control doc without altering status
                val metadataUpdate = hashMapOf<String, Any>(
                    "email" to user.email.orEmpty(),
                    "deviceId" to deviceId,
                    "deviceModel" to specs.model,
                    "deviceDisplayName" to specs.deviceDisplayName,
                    "deviceRegionModel" to specs.deviceRegionModel
                )
                if (doc.get("requestedAt") == null) {
                    metadataUpdate["requestedAt"] = FieldValue.serverTimestamp()
                }
                runCatching {
                    db.collection(COLLECTION_ACCESS_CONTROL)
                        .document(deviceId)
                        .set(metadataUpdate, SetOptions.merge())
                        .awaitResult()
                }

                if (parsedStatus == AccessGateStatus.DELETED) {
                    runCatching {
                        db.collection(COLLECTION_DEVICES)
                            .document(deviceId)
                            .set(
                                mapOf(
                                    "deviceId" to deviceId,
                                    "uid" to user.uid,
                                    "email" to user.email.orEmpty(),
                                    "displayName" to user.displayName.orEmpty(),
                                    "photoUrl" to (user.photoUrl?.toString().orEmpty()),
                                    "deviceDisplayName" to specs.deviceDisplayName,
                                    "deviceRegionModel" to specs.deviceRegionModel,
                                    "isActive" to true,
                                    "lastSeenAt" to FieldValue.serverTimestamp(),
                                    "status" to "pending_approval"
                                ),
                                SetOptions.merge()
                            )
                            .awaitResult()
                    }
                }

                val accessResult = AccessControlResult(
                    gateStatus = parsedStatus,
                    reason = reason,
                    checkedFromNetwork = true
                )
                persistAccessState(cachedAppContext, accessResult, isFromCache = false)
                Result.success(accessResult)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeAccessControl(
        deviceId: String,
        context: Context? = cachedAppContext
    ): Flow<AccessControlResult> = callbackFlow {
        val appCtx = (context ?: cachedAppContext)?.applicationContext
        val user = currentUser(appCtx)
        val db = getDbOrNull(appCtx)
        if (user == null || user.uid.isBlank() || deviceId.isBlank() || db == null) {
            close()
            return@callbackFlow
        }

        val path = "$COLLECTION_ACCESS_CONTROL/$deviceId"
        val registration = db.collection(COLLECTION_ACCESS_CONTROL)
            .document(deviceId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val isFromCache = snapshot.metadata.isFromCache
                val result = if (!snapshot.exists()) {
                    AccessControlResult(
                        gateStatus = AccessGateStatus.PENDING_APPROVAL,
                        reason = "",
                        checkedFromNetwork = !isFromCache
                    )
                } else {
                    val rawStatus = snapshot.getString("status")
                    val reason = snapshot.getString("reason").orEmpty()
                    val parsedStatus = CloudConfigParser.parseAccessControlStatus(rawStatus)
                    AccessControlResult(
                        gateStatus = parsedStatus,
                        reason = reason,
                        checkedFromNetwork = !isFromCache
                    )
                }

                persistAccessState(appCtx, result, isFromCache = isFromCache)
                trySend(result)
            }

        awaitClose {
            runCatching { registration.remove() }
        }
    }

    private fun parseRemoteUpdateConfig(data: Map<String, Any?>): RemoteForceUpdateConfig {
        return RemoteForceUpdateConfig(
            forceUpdate = CloudConfigParser.parseBooleanField(data["forceUpdate"]),
            minSupportedVersionCode = CloudConfigParser.parseLongField(data["minSupportedVersionCode"]),
            latestVersionCode = CloudConfigParser.parseLongField(data["latestVersionCode"]),
            latestVersionName = (data["latestVersionName"] as? String).orEmpty().trim(),
            message = (data["message"] as? String).orEmpty().trim(),
            downloadUrl = (data["downloadUrl"] as? String).orEmpty().trim(),
            apkUrlLegacy = (data["apkUrlLegacy"] as? String).orEmpty().trim(),
            apkUrlAndroid14 = (data["apkUrlAndroid14"] as? String).orEmpty().trim()
        )
    }

    suspend fun fetchRemoteUpdateConfig(): Result<RemoteForceUpdateConfig> {
        val db = getDbOrNull()
            ?: return Result.failure(IllegalStateException("Firestore not initialized"))
        val path = "$COLLECTION_APP_CONFIG/$DOC_UPDATE"

        return try {
            val doc = db.collection(COLLECTION_APP_CONFIG)
                .document(DOC_UPDATE)
                .get(Source.SERVER)
                .awaitResult()

            if (!doc.exists()) {
                Result.success(RemoteForceUpdateConfig())
            } else {
                Result.success(parseRemoteUpdateConfig(doc.data ?: emptyMap()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeRemoteUpdateConfig(context: Context? = cachedAppContext): Flow<RemoteForceUpdateConfig> = callbackFlow {
        val db = getDbOrNull(context)
        if (db == null) {
            close()
            return@callbackFlow
        }
        val path = "$COLLECTION_APP_CONFIG/$DOC_UPDATE"
        val registration = db.collection(COLLECTION_APP_CONFIG)
            .document(DOC_UPDATE)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, path)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                if (!snapshot.exists()) {
                    trySend(RemoteForceUpdateConfig())
                } else {
                    trySend(parseRemoteUpdateConfig(snapshot.data ?: emptyMap()))
                }
            }
        awaitClose {
            runCatching { registration.remove() }
        }
    }

    private fun extractTimestampMs(raw: Any?): Long {
        return when (raw) {
            is com.google.firebase.Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    fun observeAnnouncements(context: Context? = cachedAppContext): Flow<List<AppAnnouncement>> = callbackFlow {
        val db = getDbOrNull(context)
        if (db == null || currentUser(context) == null) {
            close()
            return@callbackFlow
        }
        val registration = db.collection(COLLECTION_ANNOUNCEMENTS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, COLLECTION_ANNOUNCEMENTS)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val title = (data["title"] as? String).orEmpty().trim()
                    val body = ((data["body"] as? String) ?: (data["message"] as? String)).orEmpty().trim()
                    if (title.isBlank() && body.isBlank()) return@mapNotNull null
                    val createdMs = extractTimestampMs(data["createdAt"])
                        .takeIf { it > 0L }
                        ?: extractTimestampMs(data["updatedAt"])
                    AppAnnouncement(
                        id = doc.id,
                        title = title,
                        body = body,
                        senderName = ((data["senderName"] as? String) ?: (data["author"] as? String)).orEmpty().ifBlank { "Admin" },
                        createdAtMs = createdMs
                    )
                }.sortedByDescending { it.createdAtMs }
                trySend(items)
            }
        awaitClose {
            runCatching { registration.remove() }
        }
    }

    fun observeDeviceMessages(
        deviceId: String,
        context: Context? = cachedAppContext
    ): Flow<List<DeviceInboxMessage>> = callbackFlow {
        val db = getDbOrNull(context)
        if (db == null || deviceId.isBlank() || currentUser(context) == null) {
            close()
            return@callbackFlow
        }
        val path = "$COLLECTION_DEVICE_MESSAGES/$deviceId/$SUBCOLLECTION_MESSAGES"
        val registration = db.collection(COLLECTION_DEVICE_MESSAGES)
            .document(deviceId)
            .collection(SUBCOLLECTION_MESSAGES)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.LIST, path)
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                val items = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val text = ((data["text"] as? String) ?: (data["message"] as? String) ?: (data["body"] as? String)).orEmpty().trim()
                    if (text.isBlank()) return@mapNotNull null
                    val role = ((data["senderRole"] as? String) ?: (data["senderType"] as? String)).orEmpty().ifBlank { "user" }
                    val createdMs = extractTimestampMs(data["createdAt"])
                        .takeIf { it > 0L }
                        ?: extractTimestampMs(data["timestamp"])
                    val canReply = if (data.containsKey("canReply")) {
                        CloudConfigParser.parseBooleanField(data["canReply"])
                    } else {
                        true
                    }
                    DeviceInboxMessage(
                        id = doc.id,
                        text = text,
                        senderRole = role,
                        senderName = (data["senderName"] as? String).orEmpty(),
                        senderEmail = (data["senderEmail"] as? String).orEmpty(),
                        canReply = canReply,
                        createdAtMs = createdMs
                    )
                }.sortedBy { it.createdAtMs }
                trySend(items)
            }
        awaitClose {
            runCatching { registration.remove() }
        }
    }

    suspend fun sendDeviceMessage(
        deviceId: String,
        text: String,
        senderName: String,
        senderEmail: String,
        deviceRegionModel: String
    ): Result<Unit> {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Message cannot be blank"))
        }
        val user = currentUser()
            ?: return Result.failure(IllegalStateException("User must be signed in"))
        val db = getDbOrNull()
            ?: return Result.failure(IllegalStateException("Firestore not initialized"))
        if (deviceId.isBlank()) {
            return Result.failure(IllegalStateException("Blank deviceId"))
        }

        val threadRef = db.collection(COLLECTION_DEVICE_MESSAGES).document(deviceId)
        val path = "$COLLECTION_DEVICE_MESSAGES/$deviceId/$SUBCOLLECTION_MESSAGES"
        return try {
            val messagePayload = hashMapOf<String, Any>(
                "text" to cleanText,
                "senderRole" to "user",
                "senderType" to "device",
                "uid" to user.uid,
                "senderName" to senderName.ifBlank { user.displayName.orEmpty().ifBlank { "User" } },
                "senderEmail" to senderEmail.ifBlank { user.email.orEmpty() },
                "deviceId" to deviceId,
                "deviceRegionModel" to deviceRegionModel,
                "canReply" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "clientCreatedAtMs" to System.currentTimeMillis()
            )
            threadRef.collection(SUBCOLLECTION_MESSAGES).add(messagePayload).awaitResult()
            runCatching {
                threadRef.set(
                    mapOf(
                        "deviceId" to deviceId,
                        "email" to senderEmail.ifBlank { user.email.orEmpty() },
                        "displayName" to senderName.ifBlank { user.displayName.orEmpty() },
                        "deviceRegionModel" to deviceRegionModel,
                        "lastMessage" to cleanText,
                        "lastSenderRole" to "user",
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).awaitResult()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
        val causes = generateSequence(exception) { it.cause }
        val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
            ?: causes.firstOrNull { it !is CancellationException }
            ?: exception

        val currentUser = currentUser()
        val providerInfoList = currentUser?.providerData?.map { provider ->
            JSONObject().apply {
                put("providerId", provider.providerId)
                put("email", provider.email)
            }
        } ?: emptyList()

        val authInfoJson = JSONObject().apply {
            put("userId", currentUser?.uid)
            put("email", currentUser?.email)
            put("emailVerified", currentUser?.isEmailVerified)
            put("tenantId", currentUser?.tenantId)
            put("providerInfo", JSONArray(providerInfoList))
        }

        val errorInfoJson = JSONObject().apply {
            put("error", rootError.message ?: rootError.toString())
            put("operationType", operationType.value)
            put("path", path)
            put("authInfo", authInfoJson)
        }

        val jsonString = errorInfoJson.toString()
        Log.e(TAG_FIRESTORE_ERR, "Firestore Error: $jsonString")
        return jsonString
    }
}
