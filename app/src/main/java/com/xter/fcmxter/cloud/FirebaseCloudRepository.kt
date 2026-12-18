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
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestore
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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

    private const val TAG_AUTH = "FcmXterAuth"
    private const val TAG_FIRESTORE_ERR = "FirestoreError"
    private const val COLLECTION_DEVICES = "devices"
    private const val COLLECTION_ACCESS_CONTROL = "access_control"
    private const val COLLECTION_APP_CONFIG = "app_config"
    private const val DOC_UPDATE = "update"

    fun currentUser(): FirebaseUser? = runCatching { Firebase.auth.currentUser }.getOrNull()

    fun getCurrentProfile(): CloudUserProfile? {
        val user = currentUser() ?: return null
        return CloudUserProfile(
            uid = user.uid,
            email = user.email.orEmpty(),
            displayName = user.displayName.orEmpty().ifBlank { user.email?.substringBefore('@').orEmpty() },
            photoUrl = user.photoUrl?.toString().orEmpty()
        )
    }

    fun getAuthOrNull(): FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()

    private fun getDbOrNull(): FirebaseFirestore? = runCatching { Firebase.firestore }.getOrNull()

    fun resolveWebClientId(context: Context): String? {
        return runCatching { context.getString(R.string.default_web_client_id).trim() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
    }

    @Suppress("DEPRECATION")
    fun buildLegacyGoogleSignInClient(context: Context) = resolveWebClientId(context)?.let { webClientId ->
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        GoogleSignIn.getClient(context, gso)
    }

    suspend fun attemptSilentGoogleSignIn(context: Context): Result<FirebaseUser> {
        val existing = currentUser()
        if (existing != null) return Result.success(existing)

        val activity = context.findHostActivity()
            ?: return Result.failure(IllegalStateException("Missing Activity context"))
        val clientId = resolveWebClientId(context)
            ?: return Result.failure(IllegalStateException("Missing default_web_client_id"))

        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                signInFirebaseWithGoogleIdToken(idToken)
            } else {
                Result.failure(IllegalStateException("Unexpected credential type"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    sealed class CredentialSignInOutcome {
        data class Success(val user: FirebaseUser) : CredentialSignInOutcome()
        data object Cancelled : CredentialSignInOutcome()
        data class NeedsLegacyFallback(val cause: Throwable) : CredentialSignInOutcome()
        data class Error(val message: String, val cause: Throwable? = null) : CredentialSignInOutcome()
    }

    suspend fun signInInteractiveWithCredentialManager(context: Context): CredentialSignInOutcome {
        val activity = context.findHostActivity()
            ?: return CredentialSignInOutcome.Error("Missing Activity context")
        val clientId = resolveWebClientId(context)
            ?: return CredentialSignInOutcome.Error("Google Sign-In config missing (default_web_client_id)")

        val credentialManager = CredentialManager.create(context)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authRes = signInFirebaseWithGoogleIdToken(idToken)
                authRes.fold(
                    onSuccess = { CredentialSignInOutcome.Success(it) },
                    onFailure = { CredentialSignInOutcome.Error(it.localizedMessage ?: "Firebase Auth failed", it) }
                )
            } else {
                CredentialSignInOutcome.Error("Unexpected credential type")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG_AUTH, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            CredentialSignInOutcome.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialException) {
            Log.w(TAG_AUTH, "CredentialManager error (${e.type}), falling back to GoogleSignInClient: ${e.message}", e)
            CredentialSignInOutcome.NeedsLegacyFallback(e)
        } catch (e: Exception) {
            Log.e(TAG_AUTH, "Google Sign-In failed", e)
            CredentialSignInOutcome.NeedsLegacyFallback(e)
        }
    }

    suspend fun signInFirebaseWithGoogleIdToken(idToken: String): Result<FirebaseUser> {
        return try {
            val auth = getAuthOrNull()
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
            Log.e(TAG_AUTH, "Firebase signInWithCredential failed", e)
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    suspend fun signOut(context: Context, deviceId: String) {
        withContext(NonCancellable) {
            val user = currentUser()
            val db = getDbOrNull()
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
                buildLegacyGoogleSignInClient(context)?.signOut()?.awaitResult()
            }
            runCatching {
                getAuthOrNull()?.signOut()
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
            "fcmStatus" to fcmStatus,
            "manufacturer" to specs.manufacturer,
            "brand" to specs.brand,
            "model" to specs.model,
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
            "batteryTech" to specs.batteryTech
        )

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

    suspend fun checkAccessControl(deviceId: String): Result<AccessControlResult> {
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
                Result.success(
                    AccessControlResult(
                        gateStatus = AccessGateStatus.APPROVED,
                        reason = "",
                        checkedFromNetwork = true
                    )
                )
            } else {
                val rawStatus = doc.getString("status")
                val reason = doc.getString("reason").orEmpty()
                val parsedStatus = CloudConfigParser.parseAccessControlStatus(rawStatus)

                if (parsedStatus == AccessGateStatus.DELETED) {
                    // Record pending approval on devices/{deviceId} so admin can re-approve on web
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
                                    "isActive" to true,
                                    "lastSeenAt" to FieldValue.serverTimestamp(),
                                    "status" to "pending_approval"
                                ),
                                SetOptions.merge()
                            )
                            .awaitResult()
                    }
                }

                Result.success(
                    AccessControlResult(
                        gateStatus = parsedStatus,
                        reason = reason,
                        checkedFromNetwork = true
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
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
                val data = doc.data ?: emptyMap<String, Any?>()
                val config = RemoteForceUpdateConfig(
                    forceUpdate = CloudConfigParser.parseBooleanField(data["forceUpdate"]),
                    minSupportedVersionCode = CloudConfigParser.parseLongField(data["minSupportedVersionCode"]),
                    latestVersionCode = CloudConfigParser.parseLongField(data["latestVersionCode"]),
                    latestVersionName = (data["latestVersionName"] as? String).orEmpty().trim(),
                    message = (data["message"] as? String).orEmpty().trim(),
                    downloadUrl = (data["downloadUrl"] as? String).orEmpty().trim()
                )
                Result.success(config)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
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
