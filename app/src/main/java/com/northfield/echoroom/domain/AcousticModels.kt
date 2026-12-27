package com.northfield.echoroom.domain

import kotlinx.serialization.Serializable

@Serializable
enum class OctaveBand(val centerHz: Int, val label: String) {
    HZ_63(63, "63"),
    HZ_125(125, "125"),
    HZ_250(250, "250"),
    HZ_500(500, "500"),
    HZ_1000(1000, "1k"),
    HZ_2000(2000, "2k"),
    HZ_4000(4000, "4k"),
    HZ_8000(8000, "8k"),
}

@Serializable
enum class RoomPurpose(
    val displayName: String,
    val targetMinRt60: Float,
    val targetMaxRt60: Float,
) {
    CONTROL_ROOM("Mastering / Control Room", 0.25f, 0.42f),
    VOCAL_BOOTH("Vocal / Podcast Booth", 0.16f, 0.28f),
    LISTENING_ROOM("Hi-Fi Listening Room", 0.35f, 0.58f),
    HOME_THEATER("Home Theater", 0.30f, 0.50f),
}

@Serializable
enum class ModeType {
    AXIAL,
    TANGENTIAL,
}

@Serializable
data class RoomDimensions(
    val id: String = "studio-a",
    val name: String = "Studio A — Control Room",
    val lengthFt: Float = 15.5f,
    val widthFt: Float = 12.0f,
    val heightFt: Float = 8.5f,
    val purpose: RoomPurpose = RoomPurpose.CONTROL_ROOM,
    val sabineAbsorptionAlpha: Float = 0.24f,
)

@Serializable
data class SpeakerListenerGeometry(
    val leftSpeakerXNorm: Float = 0.24f,
    val leftSpeakerYNorm: Float = 0.18f,
    val rightSpeakerXNorm: Float = 0.76f,
    val rightSpeakerYNorm: Float = 0.18f,
    val listenerXNorm: Float = 0.50f,
    val listenerYNorm: Float = 0.58f,
)

@Serializable
data class BandDecayMetrics(
    val band: OctaveBand,
    val rt60Seconds: Float,
    val edtSeconds: Float,
    val t20Seconds: Float,
    val t30Seconds: Float,
    val snrDb: Float,
    val schroederCurveDb: List<Float>,
)

@Serializable
data class ImpulseMeasurement(
    val id: String,
    val roomId: String,
    val roomName: String,
    val timestampEpochMs: Long,
    val sourceLabel: String,
    val micProfileName: String,
    val usedUnprocessedSource: Boolean,
    val bandMetrics: List<BandDecayMetrics>,
    val averageRt60Seconds: Float,
    val modalGrade: String,
    val notes: String = "",
)

@Serializable
data class ReflectionStrike(
    val sourceLabel: String,
    val wallLabel: String,
    val strikeXFt: Float,
    val strikeYFt: Float,
    val mirrorSourceXFt: Float,
    val mirrorSourceYFt: Float,
    val directPathFt: Float,
    val reflectedPathFt: Float,
    val delayMs: Float,
    val isDangerousEarlyReflection: Boolean,
)

@Serializable
data class RoomMode(
    val orderLabel: String,
    val p: Int,
    val q: Int,
    val r: Int,
    val frequencyHz: Float,
    val modeType: ModeType,
    val isClusteredWarning: Boolean,
)

@Serializable
data class CalibrationPoint(
    val frequencyHz: Float,
    val offsetDb: Float,
)

@Serializable
data class MicCalibrationCurve(
    val name: String,
    val points: List<CalibrationPoint>,
)

@Serializable
data class TreatmentPlacement(
    val id: String,
    val priority: Int,
    val title: String,
    val wallOrCorner: String,
    val coordinatesText: String,
    val dimensionsText: String,
    val targetBands: String,
    val diyOption: String,
    val commercialOption: String,
    val expectedRt60DeltaSeconds: Float,
)

@Serializable
data class TreatmentPlan(
    val id: String,
    val roomId: String,
    val roomName: String,
    val createdAtEpochMs: Long,
    val providerLabel: String,
    val summary: String,
    val placements: List<TreatmentPlacement>,
    val rawJson: String,
)
