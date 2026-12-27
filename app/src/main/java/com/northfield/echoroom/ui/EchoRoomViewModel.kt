package com.northfield.echoroom.ui

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.northfield.echoroom.BuildConfig
import com.northfield.echoroom.audio.AudioCaptureResult
import com.northfield.echoroom.audio.StudioAudioHardware
import com.northfield.echoroom.billing.BillingController
import com.northfield.echoroom.billing.BillingEntitlementManager
import com.northfield.echoroom.billing.EntitlementState
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.cloud.CloudAccountState
import com.northfield.echoroom.cloud.FirebaseAcousticSyncRepository
import com.northfield.echoroom.cloud.FirebaseTreatmentAiService
import com.northfield.echoroom.data.local.EchoRoomDatabase
import com.northfield.echoroom.data.local.MeasurementEntity
import com.northfield.echoroom.data.local.RoomProfileEntity
import com.northfield.echoroom.data.local.StudioPreferences
import com.northfield.echoroom.data.local.TreatmentPlanEntity
import com.northfield.echoroom.data.local.UserPreferencesRepository
import com.northfield.echoroom.domain.AcousticDspEngine
import com.northfield.echoroom.domain.ExportSanitizer
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.MicCalibrationParser
import com.northfield.echoroom.domain.OctaveBand
import com.northfield.echoroom.domain.ReflectionStrike
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomGeometrySolver
import com.northfield.echoroom.domain.RoomMode
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.domain.TreatmentPlan
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class EchoRoomUiState(
    val activeRoom: RoomDimensions = RoomDimensions(),
    val activeGeometry: SpeakerListenerGeometry = SpeakerListenerGeometry(),
    val savedRooms: List<Pair<RoomDimensions, SpeakerListenerGeometry>> = listOf(
        RoomDimensions() to SpeakerListenerGeometry(),
    ),
    val measurements: List<ImpulseMeasurement> = emptyList(),
    val activeMeasurement: ImpulseMeasurement? = null,
    val selectedBandIndex: Int = 3,
    val reflectionStrikes: List<ReflectionStrike> = emptyList(),
    val roomModes: List<RoomMode> = emptyList(),
    val modalGrade: String = "A",
    val treatmentPlans: List<TreatmentPlan> = emptyList(),
    val preferences: StudioPreferences = StudioPreferences(),
    val entitlement: EntitlementState = EntitlementState(),
    val cloudAccount: CloudAccountState = CloudAccountState(),
    val supportsUnprocessedAudio: Boolean = false,
    val isCapturing: Boolean = false,
    val captureStatusText: String = "",
    val liveDbfs: Float = -60f,
    val isGeneratingPlan: Boolean = false,
    val statusBanner: String? = null,
)

private data class RuntimeTransientState(
    val selectedBandIndex: Int = 3,
    val isCapturing: Boolean = false,
    val captureStatusText: String = "",
    val liveDbfs: Float = -60f,
    val isGeneratingPlan: Boolean = false,
    val previewProOverride: Boolean? = null,
    val statusBanner: String? = null,
)

data class EchoRoomStorage(
    val database: EchoRoomDatabase,
    val prefsRepo: UserPreferencesRepository,
)

class EchoRoomViewModel(
    private val appContext: Context,
    storage: EchoRoomStorage,
    private val billingController: BillingController,
    private val syncRepo: FirebaseAcousticSyncRepository,
    private val aiService: FirebaseTreatmentAiService,
    private val savedStateHandle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {
    private val database = storage.database
    private val prefsRepo = storage.prefsRepo
    private val json: Json = Json { ignoreUnknownKeys = true }
    private val transientState =
        MutableStateFlow(
            RuntimeTransientState(
                selectedBandIndex = savedStateHandle["selected_band_index"] ?: 3,
            ),
        )
    private val supportsUnprocessed = StudioAudioHardware.supportsUnprocessedAudio(appContext)

    private val localDataFlow =
        combine(
            database.roomProfileDao().observeAll(),
            database.measurementDao().observeRecent(),
            database.treatmentPlanDao().observeAll(),
            prefsRepo.preferencesFlow,
        ) { roomEntities, measurementEntities, planEntities, prefs ->
            val rooms =
                if (roomEntities.isEmpty()) {
                    listOf(RoomDimensions() to SpeakerListenerGeometry())
                } else {
                    roomEntities.map { it.toDimensions() to it.toGeometry() }
                }
            val activePair = rooms.firstOrNull { it.first.id == prefs.activeRoomId } ?: rooms.first()
            val measurements = measurementEntities.map { it.toDomain(json) }
            val plans = planEntities.map { it.toDomain(json) }
            QuadData(rooms, activePair, measurements, plans, prefs)
        }

    val uiState: StateFlow<EchoRoomUiState> =
        combine(
            localDataFlow,
            billingController.state,
            syncRepo.accountState,
            transientState,
        ) { local, entitlement, cloud, runtime ->
            val activeRoom = local.activePair.first
            val activeGeom = local.activePair.second
            val strikes = RoomGeometrySolver.solveFirstReflections(activeRoom, activeGeom)
            val modes = RoomGeometrySolver.solveModes(activeRoom)
            val grade = RoomGeometrySolver.evaluateModalGrade(modes)
            val activeMeasurement =
                local.measurements.firstOrNull { it.roomId == activeRoom.id }
                    ?: local.measurements.firstOrNull()
            val previewActive = runtime.previewProOverride ?: local.prefs.previewProEnabled
            val resolvedEntitlement =
                entitlement.copy(
                    isPreviewPro = previewActive,
                    activePlanLabel =
                        when {
                            entitlement.isPaidPro -> entitlement.activePlanLabel
                            previewActive -> "EchoRoom Pro (Preview)"
                            else -> entitlement.activePlanLabel
                        },
                )
            EchoRoomUiState(
                activeRoom = activeRoom,
                activeGeometry = activeGeom,
                savedRooms = local.rooms,
                measurements = local.measurements,
                activeMeasurement = activeMeasurement,
                selectedBandIndex = runtime.selectedBandIndex.coerceIn(0, OctaveBand.entries.lastIndex),
                reflectionStrikes = strikes,
                roomModes = modes,
                modalGrade = grade,
                treatmentPlans = local.plans,
                preferences = local.prefs,
                entitlement = resolvedEntitlement,
                cloudAccount = cloud,
                supportsUnprocessedAudio = supportsUnprocessed,
                isCapturing = runtime.isCapturing,
                captureStatusText = runtime.captureStatusText,
                liveDbfs = runtime.liveDbfs,
                isGeneratingPlan = runtime.isGeneratingPlan,
                statusBanner = runtime.statusBanner,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = EchoRoomUiState(supportsUnprocessedAudio = supportsUnprocessed),
        )

    init {
        billingController.start()
        syncRepo.refreshSession()
        viewModelScope.launch {
            seedDefaultRoomIfNeeded()
        }
    }

    fun onResumeLifecycle() {
        billingController.onResumeRefresh()
        syncRepo.refreshSession()
    }

    fun selectBand(index: Int) {
        val clamped = index.coerceIn(0, OctaveBand.entries.lastIndex)
        savedStateHandle["selected_band_index"] = clamped
        transientState.update { it.copy(selectedBandIndex = clamped) }
    }

    fun dismissBanner() {
        transientState.update { it.copy(statusBanner = null) }
    }

    fun showBanner(message: String) {
        transientState.update { it.copy(statusBanner = message) }
    }

    fun captureClapImpulse() {
        val current = uiState.value
        if (current.isCapturing) return
        viewModelScope.launch {
            transientState.update {
                it.copy(isCapturing = true, captureStatusText = "Listening for sharp hand clap...", liveDbfs = -52f)
            }
            val res =
                StudioAudioHardware.captureClapImpulse(
                    context = appContext,
                    preferUnprocessed = current.preferences.preferUnprocessedAudio,
                ) { dbfs ->
                    transientState.update { it.copy(liveDbfs = dbfs) }
                }
            handleCaptureResult(res, sourceLabel = "Clap Impulse")
        }
    }

    fun captureLogSineSweep() {
        val current = uiState.value
        if (current.isCapturing) return
        viewModelScope.launch {
            transientState.update {
                it.copy(
                    isCapturing = true,
                    captureStatusText = "Playing 20 Hz–18 kHz log-sine sweep...",
                    liveDbfs = -45f,
                )
            }
            val res =
                StudioAudioHardware.playAndCaptureLogSweep(
                    context = appContext,
                    preferUnprocessed = current.preferences.preferUnprocessedAudio,
                ) { dbfs ->
                    transientState.update { it.copy(liveDbfs = dbfs) }
                }
            handleCaptureResult(res, sourceLabel = "Log-Sine Sweep")
        }
    }

    fun runSyntheticStudioSweep(label: String = "Studio Reference Impulse") {
        val current = uiState.value
        viewModelScope.launch {
            transientState.update {
                it.copy(isCapturing = true, captureStatusText = "Computing Schroeder EDC...", liveDbfs = -12f)
            }
            val measurement =
                withContext(Dispatchers.Default) {
                    val ir = AcousticDspEngine.synthesizeStudioImpulse(current.activeRoom)
                    buildMeasurementFromSamples(
                        samples = ir,
                        current = current,
                        sourceLabel = label,
                        usedUnprocessed = current.preferences.preferUnprocessedAudio && supportsUnprocessed,
                    )
                }
            withContext(Dispatchers.IO) {
                database.measurementDao().upsert(MeasurementEntity.from(measurement, json))
            }
            transientState.update {
                it.copy(
                    isCapturing = false,
                    captureStatusText = "",
                    liveDbfs = -60f,
                    statusBanner = "Captured ${measurement.roomName} — Avg RT60 ${
                        String.format(java.util.Locale.US, "%.2fs", measurement.averageRt60Seconds)
                    }",
                )
            }
        }
    }

    fun deleteMeasurement(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            database.measurementDao().deleteById(id)
        }
    }

    fun importMicCalibration(
        fileName: String,
        rawText: String,
    ) {
        val parsed = MicCalibrationParser.parse(fileName, rawText)
        parsed.onSuccess { curve ->
            viewModelScope.launch {
                prefsRepo.setMicCalibration(curve)
                transientState.update {
                    it.copy(statusBanner = "Loaded ${curve.name} (${curve.points.size} calibration points).")
                }
            }
        }.onFailure { err ->
            transientState.update { it.copy(statusBanner = err.message ?: "Invalid calibration file.") }
        }
    }

    fun clearMicCalibration() {
        viewModelScope.launch {
            prefsRepo.setMicCalibration(null)
            transientState.update { it.copy(statusBanner = "Cleared external mic calibration.") }
        }
    }

    fun updateActiveRoom(
        lengthFt: Float? = null,
        widthFt: Float? = null,
        heightFt: Float? = null,
        purpose: RoomPurpose? = null,
        alpha: Float? = null,
    ) {
        val current = uiState.value
        val updated =
            current.activeRoom.copy(
                lengthFt = (lengthFt ?: current.activeRoom.lengthFt).coerceIn(6f, 60f),
                widthFt = (widthFt ?: current.activeRoom.widthFt).coerceIn(6f, 60f),
                heightFt = (heightFt ?: current.activeRoom.heightFt).coerceIn(6.5f, 24f),
                purpose = purpose ?: current.activeRoom.purpose,
                sabineAbsorptionAlpha = (alpha ?: current.activeRoom.sabineAbsorptionAlpha).coerceIn(0.05f, 0.85f),
            )
        persistRoom(updated, current.activeGeometry)
    }

    fun updateGeometry(geometry: SpeakerListenerGeometry) {
        val current = uiState.value
        persistRoom(current.activeRoom, geometry)
    }

    fun createNewRoom(
        name: String,
        lengthFt: Float,
        widthFt: Float,
        heightFt: Float,
        purpose: RoomPurpose,
    ) {
        val cleanName = name.trim().ifBlank { "Room ${uiState.value.savedRooms.size + 1}" }
        val room =
            RoomDimensions(
                id = "room-${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                lengthFt = lengthFt.coerceIn(6f, 60f),
                widthFt = widthFt.coerceIn(6f, 60f),
                heightFt = heightFt.coerceIn(6.5f, 24f),
                purpose = purpose,
            )
        val geom = SpeakerListenerGeometry()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                database.roomProfileDao().upsert(RoomProfileEntity.from(room, geom))
            }
            prefsRepo.setActiveRoomId(room.id)
            transientState.update { it.copy(statusBanner = "Created room \"$cleanName\".") }
        }
    }

    fun selectRoom(roomId: String) {
        viewModelScope.launch {
            prefsRepo.setActiveRoomId(roomId)
        }
    }

    fun generateTreatmentPlan(photos: List<Bitmap>) {
        val current = uiState.value
        if (!current.entitlement.isProActive) {
            transientState.update {
                it.copy(statusBanner = "AI Room-Photo Acoustic Planner requires EchoRoom Pro.")
            }
            return
        }
        viewModelScope.launch {
            transientState.update { it.copy(isGeneratingPlan = true) }
            val plan =
                aiService.generateTreatmentPlan(
                    room = current.activeRoom,
                    measurement = current.activeMeasurement,
                    strikes = current.reflectionStrikes,
                    roomPhotos = photos,
                )
            withContext(Dispatchers.IO) {
                database.treatmentPlanDao().upsert(TreatmentPlanEntity.from(plan, json))
            }
            transientState.update {
                it.copy(
                    isGeneratingPlan = false,
                    statusBanner = "Generated treatment plan via ${plan.providerLabel}.",
                )
            }
        }
    }

    fun setPreferUnprocessed(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPreferUnprocessed(enabled) }
    }

    fun setUseMetricUnits(metric: Boolean) {
        viewModelScope.launch { prefsRepo.setUseMetricUnits(metric) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setUseDynamicColor(enabled) }
    }

    fun setPreviewPro(enabled: Boolean) {
        if (!BuildConfig.DEBUG && BuildConfig.BILLING_ENABLED) return
        transientState.update { it.copy(previewProOverride = enabled) }
        billingController.setPreviewPro(enabled)
        viewModelScope.launch {
            prefsRepo.setPreviewProEnabled(enabled)
        }
    }

    fun purchasePro(
        activity: Activity,
        tier: ProPlanTier,
    ) {
        billingController.launchPurchase(activity, tier)
    }

    fun restorePurchases() {
        billingController.restorePurchases()
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            val res = syncRepo.signInWithGoogle(activity)
            res.onFailure { err ->
                transientState.update { it.copy(statusBanner = err.message ?: "Sign-in failed.") }
            }
        }
    }

    fun signOut() {
        syncRepo.signOut()
    }

    fun deleteCloudData() {
        viewModelScope.launch {
            val res = syncRepo.deleteCloudWorkspaceAndSignOut()
            res.onSuccess {
                transientState.update { it.copy(statusBanner = "Cloud data deleted and signed out.") }
            }.onFailure { err ->
                transientState.update { it.copy(statusBanner = err.message ?: "Cloud deletion unavailable.") }
            }
        }
    }

    fun syncCloud() {
        val current = uiState.value
        if (!current.entitlement.isProActive) {
            transientState.update { it.copy(statusBanner = "Cloud Sync is an EchoRoom Pro feature.") }
            return
        }
        viewModelScope.launch {
            val res =
                syncRepo.syncWorkspaceToCloud(
                    rooms = current.savedRooms,
                    measurements = current.measurements,
                    plans = current.treatmentPlans,
                    preferences = current.preferences,
                )
            res.onSuccess { epoch ->
                prefsRepo.setLastSyncedEpoch(epoch)
                transientState.update { it.copy(statusBanner = "Studio workspace synced to EchoRoom Cloud.") }
            }.onFailure { err ->
                transientState.update { it.copy(statusBanner = err.message ?: "Cloud sync unavailable.") }
            }
        }
    }

    fun buildActiveCsv(): String? {
        val measurement = uiState.value.activeMeasurement ?: return null
        return ExportSanitizer.buildOctaveCsv(measurement)
    }

    fun buildActiveTextSummary(): String {
        val state = uiState.value
        return ExportSanitizer.buildRoomModeTextSummary(
            room = state.activeRoom,
            measurement = state.activeMeasurement,
            modes = state.roomModes,
            strikes = state.reflectionStrikes,
        )
    }

    private suspend fun handleCaptureResult(
        result: AudioCaptureResult,
        sourceLabel: String,
    ) {
        when (result) {
            is AudioCaptureResult.Failure -> {
                transientState.update {
                    it.copy(
                        isCapturing = false,
                        captureStatusText = "",
                        liveDbfs = -60f,
                        statusBanner = result.message,
                    )
                }
            }
            is AudioCaptureResult.Success -> {
                val current = uiState.value
                val measurement =
                    withContext(Dispatchers.Default) {
                        buildMeasurementFromSamples(
                            samples = result.samples,
                            current = current,
                            sourceLabel = sourceLabel,
                            usedUnprocessed = result.usedUnprocessedSource,
                        )
                    }
                withContext(Dispatchers.IO) {
                    database.measurementDao().upsert(MeasurementEntity.from(measurement, json))
                }
                transientState.update {
                    it.copy(
                        isCapturing = false,
                        captureStatusText = "",
                        liveDbfs = -60f,
                        statusBanner = "Saved $sourceLabel (${measurement.bandMetrics.size} octave bands).",
                    )
                }
            }
        }
    }

    private fun buildMeasurementFromSamples(
        samples: FloatArray,
        current: EchoRoomUiState,
        sourceLabel: String,
        usedUnprocessed: Boolean,
    ): ImpulseMeasurement {
        val bands =
            AcousticDspEngine.analyzeImpulseResponse(
                impulseSamples = samples,
                calibration = current.preferences.micCalibration,
            )
        val midAvg =
            bands.filter {
                it.band in listOf(OctaveBand.HZ_250, OctaveBand.HZ_500, OctaveBand.HZ_1000, OctaveBand.HZ_2000)
            }.map { it.rt60Seconds }.average().toFloat()
        val modes = RoomGeometrySolver.solveModes(current.activeRoom)
        return ImpulseMeasurement(
            id = UUID.randomUUID().toString(),
            roomId = current.activeRoom.id,
            roomName = current.activeRoom.name,
            timestampEpochMs = System.currentTimeMillis(),
            sourceLabel = sourceLabel,
            micProfileName = current.preferences.micCalibration?.name ?: "Internal Device Mic",
            usedUnprocessedSource = usedUnprocessed,
            bandMetrics = bands,
            averageRt60Seconds = midAvg,
            modalGrade = RoomGeometrySolver.evaluateModalGrade(modes),
        )
    }

    private fun persistRoom(
        room: RoomDimensions,
        geometry: SpeakerListenerGeometry,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            database.roomProfileDao().upsert(RoomProfileEntity.from(room, geometry))
        }
    }

    private suspend fun seedDefaultRoomIfNeeded() {
        withContext(Dispatchers.IO) {
            if (database.roomProfileDao().count() == 0) {
                val defaultRoom = RoomDimensions()
                val defaultGeom = SpeakerListenerGeometry()
                database.roomProfileDao().upsert(RoomProfileEntity.from(defaultRoom, defaultGeom, 1L))
            }
        }
    }

    private data class QuadData(
        val rooms: List<Pair<RoomDimensions, SpeakerListenerGeometry>>,
        val activePair: Pair<RoomDimensions, SpeakerListenerGeometry>,
        val measurements: List<ImpulseMeasurement>,
        val plans: List<TreatmentPlan>,
        val prefs: StudioPreferences,
    )

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(
            modelClass: Class<T>,
            extras: CreationExtras,
        ): T {
            val appCtx = context.applicationContext
            val handle = extras.createSavedStateHandle()
            return EchoRoomViewModel(
                appContext = appCtx,
                storage =
                    EchoRoomStorage(
                        database = EchoRoomDatabase.getInstance(appCtx),
                        prefsRepo = UserPreferencesRepository(appCtx),
                    ),
                billingController = BillingEntitlementManager(appCtx),
                syncRepo = FirebaseAcousticSyncRepository(appCtx),
                aiService = FirebaseTreatmentAiService(appCtx),
                savedStateHandle = handle,
            ) as T
        }
    }
}
