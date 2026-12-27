package com.northfield.echoroom.cloud

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.northfield.echoroom.BuildConfig
import com.northfield.echoroom.data.local.StudioPreferences
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.domain.TreatmentPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class CloudAccountState(
    val isFirebaseConfigured: Boolean = false,
    val isSignedIn: Boolean = false,
    val userUid: String? = null,
    val userEmail: String? = null,
    val displayName: String? = null,
    val statusMessage: String? = null,
    val isSyncing: Boolean = false,
)

class FirebaseAcousticSyncRepository(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val appContext = context.applicationContext
    private val _accountState = MutableStateFlow(CloudAccountState())
    val accountState: StateFlow<CloudAccountState> = _accountState.asStateFlow()

    fun refreshSession() {
        val configured = FirebaseApp.getApps(appContext).isNotEmpty()
        if (!configured) {
            _accountState.value =
                CloudAccountState(
                    isFirebaseConfigured = false,
                    statusMessage = "Offline / Local Preview Mode (cloud sync unprovisioned in this build).",
                )
            return
        }
        val auth = getTenantAuth()
        val user = auth?.currentUser
        _accountState.value =
            CloudAccountState(
                isFirebaseConfigured = true,
                isSignedIn = user != null,
                userUid = user?.uid,
                userEmail = user?.email,
                displayName = user?.displayName,
                statusMessage = if (user != null) "Signed in as ${user.email ?: user.uid}" else "Not signed in",
            )
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> =
        withContext(Dispatchers.Main) {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Cloud sync is unavailable without google-services.json."),
                )
            }
            val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
            if (webClientId.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Google Web Client ID not configured in this build."),
                )
            }

            runCatching {
                val credentialManager = CredentialManager.create(activity)
                val googleIdOption =
                    GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(webClientId)
                        .setAutoSelectEnabled(false)
                        .build()
                val request =
                    GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build()
                val result = credentialManager.getCredential(activity, request)
                val googleCred = GoogleIdTokenCredential.createFrom(result.credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val auth = getTenantAuth() ?: error("FirebaseAuth unavailable")
                auth.signInWithCredential(firebaseCred).await()
                refreshSession()
            }.onFailure { err ->
                _accountState.value =
                    _accountState.value.copy(
                        statusMessage = err.message ?: "Google sign-in canceled or unavailable.",
                    )
            }
        }

    fun signOut() {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            getTenantAuth()?.signOut()
        }
        refreshSession()
    }

    suspend fun deleteCloudWorkspaceAndSignOut(): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Cloud sync is not active in this build."))
            }
            val auth = getTenantAuth()
            val user = auth?.currentUser
                ?: return@withContext Result.failure(IllegalStateException("No signed-in cloud account found."))

            _accountState.value = _accountState.value.copy(isSyncing = true)
            runCatching {
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
                val userRoot = db.collection("users").document(user.uid)
                listOf("rooms", "rt60_sweeps", "treatment_plans").forEach { recordKind ->
                    val docs = userRoot.collection("records").document(recordKind).collection("items").get().await()
                    docs.documents.forEach { it.reference.delete().await() }
                }
                userRoot.collection("ai_history").get().await().documents.forEach { it.reference.delete().await() }
                userRoot.collection("preferences").document("studio").delete().await()
                userRoot.delete().await()
                runCatching { user.delete().await() }.onFailure { auth.signOut() }
                refreshSession()
                _accountState.value =
                    _accountState.value.copy(
                        isSyncing = false,
                        statusMessage = "Cloud workspace deleted and signed out.",
                    )
            }.onFailure { err ->
                _accountState.value =
                    _accountState.value.copy(
                        isSyncing = false,
                        statusMessage = "Cloud deletion failed: ${err.message ?: "network error"}",
                    )
            }
        }

    suspend fun syncWorkspaceToCloud(
        rooms: List<Pair<RoomDimensions, SpeakerListenerGeometry>>,
        measurements: List<ImpulseMeasurement>,
        plans: List<TreatmentPlan>,
        preferences: StudioPreferences,
    ): Result<Long> =
        withContext(Dispatchers.IO) {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Firebase unprovisioned in this build. Local Room DB remains saved."),
                )
            }
            val auth = getTenantAuth()
            val uid = auth?.currentUser?.uid
                ?: return@withContext Result.failure(
                    IllegalStateException("Sign in with Google first to sync to EchoRoom Cloud."),
                )

            _accountState.value = _accountState.value.copy(isSyncing = true)
            runCatching {
                val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), BuildConfig.FIRESTORE_DATABASE_ID)
                val now = System.currentTimeMillis()
                val userRoot = db.collection("users").document(uid)
                uploadRoomsAndSweeps(userRoot, rooms, measurements, now)
                uploadPlansAndPrefs(userRoot, plans, preferences, now)

                _accountState.value =
                    _accountState.value.copy(
                        isSyncing = false,
                        statusMessage = "Synced ${rooms.size} rooms & ${measurements.size} sweeps.",
                    )
                now
            }.onFailure { err ->
                _accountState.value =
                    _accountState.value.copy(
                        isSyncing = false,
                        statusMessage = "Sync failed: ${err.message ?: "network error"}",
                    )
            }
        }

    private suspend fun uploadRoomsAndSweeps(
        userRoot: com.google.firebase.firestore.DocumentReference,
        rooms: List<Pair<RoomDimensions, SpeakerListenerGeometry>>,
        measurements: List<ImpulseMeasurement>,
        now: Long,
    ) {
        rooms.forEach { (room, geom) ->
            userRoot.collection("records").document("rooms")
                .collection("items").document(room.id)
                .set(
                    mapOf(
                        "id" to room.id,
                        "name" to room.name,
                        "roomJson" to json.encodeToString(room),
                        "geometryJson" to json.encodeToString(geom),
                        "updatedAt" to now,
                    ),
                    SetOptions.merge(),
                ).await()
        }
        measurements.take(20).forEach { m ->
            userRoot.collection("records").document("rt60_sweeps")
                .collection("items").document(m.id)
                .set(
                    mapOf(
                        "id" to m.id,
                        "roomId" to m.roomId,
                        "averageRt60" to m.averageRt60Seconds,
                        "modalGrade" to m.modalGrade,
                        "payloadJson" to json.encodeToString(m),
                        "updatedAt" to m.timestampEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()
        }
    }

    private suspend fun uploadPlansAndPrefs(
        userRoot: com.google.firebase.firestore.DocumentReference,
        plans: List<TreatmentPlan>,
        preferences: StudioPreferences,
        now: Long,
    ) {
        plans.take(10).forEach { plan ->
            userRoot.collection("records").document("treatment_plans")
                .collection("items").document(plan.id)
                .set(
                    mapOf(
                        "id" to plan.id,
                        "roomId" to plan.roomId,
                        "providerLabel" to plan.providerLabel,
                        "payloadJson" to json.encodeToString(plan),
                        "updatedAt" to plan.createdAtEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()

            userRoot.collection("ai_history").document(plan.id)
                .set(
                    mapOf(
                        "id" to plan.id,
                        "roomName" to plan.roomName,
                        "summary" to plan.summary,
                        "createdAt" to plan.createdAtEpochMs,
                    ),
                    SetOptions.merge(),
                ).await()
        }

        userRoot.collection("preferences").document("studio")
            .set(
                mapOf(
                    "activeRoomId" to preferences.activeRoomId,
                    "preferUnprocessedAudio" to preferences.preferUnprocessedAudio,
                    "useMetricUnits" to preferences.useMetricUnits,
                    "useDynamicColor" to preferences.useDynamicColor,
                    "updatedAt" to now,
                ),
                SetOptions.merge(),
            ).await()
    }

    private fun getTenantAuth(): FirebaseAuth? =
        runCatching {
            FirebaseAuth.getInstance().apply {
                val tenant = BuildConfig.FIREBASE_TENANT_ID
                if (tenant.isNotBlank()) {
                    setTenantId(tenant)
                }
            }
        }.getOrNull()
}
