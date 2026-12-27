package com.northfield.echoroom.cloud

import android.content.Context
import android.graphics.Bitmap
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.ReflectionStrike
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.TreatmentPlacement
import com.northfield.echoroom.domain.TreatmentPlan
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class AiTreatmentResponse(
    val summary: String,
    val placements: List<AiPlacementItem>,
)

@Serializable
private data class AiPlacementItem(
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

class FirebaseTreatmentAiService(
    private val context: Context,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    suspend fun generateTreatmentPlan(
        room: RoomDimensions,
        measurement: ImpulseMeasurement?,
        strikes: List<ReflectionStrike>,
        roomPhotos: List<Bitmap>,
    ): TreatmentPlan =
        withContext(Dispatchers.IO) {
            val payloadJson = buildAcousticInputJson(room, measurement, strikes)
            if (FirebaseApp.getApps(context).isNotEmpty()) {
                val aiResult =
                    runCatching {
                        val model = Firebase.ai.generativeModel("gemini-2.5-flash")
                        val prompt = buildPrompt(payloadJson, roomPhotos.size)
                        val response =
                            model.generateContent(
                                content {
                                    roomPhotos.take(3).forEach { image(it) }
                                    text(prompt)
                                },
                            )
                        parseAiResponse(response.text.orEmpty(), room, payloadJson)
                    }.getOrNull()
                if (aiResult != null) return@withContext aiResult
            }

            buildDeterministicPhysicsPlan(room, measurement, strikes, payloadJson)
        }

    internal fun buildAcousticInputJson(
        room: RoomDimensions,
        measurement: ImpulseMeasurement?,
        strikes: List<ReflectionStrike>,
    ): String {
        val bandSummary =
            measurement?.bandMetrics?.joinToString(", ") {
                "\"${it.band.centerHz}Hz\": ${fmt2(it.rt60Seconds)}"
            } ?: "\"500Hz_sabine_est\": ${fmt2(0.45f)}"
        val strikeSummary =
            strikes.filter { it.isDangerousEarlyReflection }.take(4).joinToString("; ") { s ->
                val coords = "(${fmt1(s.strikeXFt)}ft, ${fmt1(s.strikeYFt)}ft)"
                "${s.sourceLabel} ${s.wallLabel} at $coords +${fmt1(s.delayMs)}ms"
            }
        val dimJson =
            "{\"length\": ${fmt1(room.lengthFt)}, \"width\": ${fmt1(room.widthFt)}, " +
                "\"height\": ${fmt1(room.heightFt)}}"
        return """
            {
              "roomName": "${room.name}",
              "dimensionsFt": $dimJson,
              "purpose": "${room.purpose.displayName}",
              "targetRt60Range": [${fmt2(room.purpose.targetMinRt60)}, ${fmt2(room.purpose.targetMaxRt60)}],
              "octaveRt60Seconds": {$bandSummary},
              "earlyReflections": "$strikeSummary"
            }
            """.trimIndent()
    }

    internal fun parseAiResponse(
        rawText: String,
        room: RoomDimensions,
        inputJson: String,
    ): TreatmentPlan? {
        val jsonSlice = extractJsonBlock(rawText)
        val decoded = jsonSlice?.let { runCatching { json.decodeFromString<AiTreatmentResponse>(it) }.getOrNull() }
        if (decoded == null || decoded.placements.isEmpty()) return null

        val placements =
            decoded.placements.mapIndexed { idx, item ->
                TreatmentPlacement(
                    id = "ai-${idx + 1}",
                    priority = item.priority,
                    title = item.title,
                    wallOrCorner = item.wallOrCorner,
                    coordinatesText = item.coordinatesText,
                    dimensionsText = item.dimensionsText,
                    targetBands = item.targetBands,
                    diyOption = item.diyOption,
                    commercialOption = item.commercialOption,
                    expectedRt60DeltaSeconds = item.expectedRt60DeltaSeconds,
                )
            }
        return TreatmentPlan(
            id = UUID.randomUUID().toString(),
            roomId = room.id,
            roomName = room.name,
            createdAtEpochMs = System.currentTimeMillis(),
            providerLabel = "Gemini 2.5 Flash (Firebase AI Logic)",
            summary = decoded.summary,
            placements = placements,
            rawJson = inputJson,
        )
    }

    fun buildDeterministicPhysicsPlan(
        room: RoomDimensions,
        measurement: ImpulseMeasurement?,
        strikes: List<ReflectionStrike>,
        inputJson: String,
    ): TreatmentPlan {
        val lowBandRt60 = measurement?.bandMetrics?.firstOrNull()?.rt60Seconds ?: 0.72f
        val midBandRt60 = measurement?.bandMetrics?.getOrNull(3)?.rt60Seconds ?: 0.44f
        val leftStrike = strikes.firstOrNull { it.wallLabel == "Left Wall" && it.sourceLabel == "Left" }
        val rightStrike = strikes.firstOrNull { it.wallLabel == "Right Wall" && it.sourceLabel == "Right" }

        val leftInches = ((leftStrike?.strikeYFt ?: (room.lengthFt * 0.35f)) * 12f).toInt()
        val rightInches = ((rightStrike?.strikeYFt ?: (room.lengthFt * 0.35f)) * 12f).toInt()
        val cloudCenterInches = (room.lengthFt * 0.36f * 12f).toInt()

        val placements =
            listOf(
                TreatmentPlacement(
                    id = "phys-1",
                    priority = 1,
                    title = "Front Corner Broadband Bass Traps (L/R)",
                    wallOrCorner = "Front-Left & Front-Right Tri-Corners",
                    coordinatesText = "0 in to 24 in along front/side corners, floor to ceiling",
                    dimensionsText = "24 × 48 × 6 in (straddled)",
                    targetBands = "63 Hz – 250 Hz",
                    diyOption = "2x 4-inch Rockwool Safe'n'Sound (3 lb/ft³) in cedar frames with burlap",
                    commercialOption = "GIK Acoustics Monster Bass Trap (with range limiter)",
                    expectedRt60DeltaSeconds = -(lowBandRt60 * 0.28f).coerceIn(0.06f, 0.25f),
                ),
                TreatmentPlacement(
                    id = "phys-2",
                    priority = 2,
                    title = "Side First-Reflection Broadband Panels",
                    wallOrCorner = "Left & Right Side Walls",
                    coordinatesText =
                        "Left @ $leftInches in from front wall; Right @ $rightInches in, ear 46 in",
                    dimensionsText = "24 × 48 × 4 in (2 in air gap)",
                    targetBands = "250 Hz – 4 kHz",
                    diyOption = "4-inch Owens Corning 703 wrapped in Guilford of Maine fabric",
                    commercialOption = "GIK 244 Bass Trap / Primacoustic Broadway 4 in",
                    expectedRt60DeltaSeconds = -(midBandRt60 * 0.22f).coerceIn(0.04f, 0.16f),
                ),
                TreatmentPlacement(
                    id = "phys-3",
                    priority = 3,
                    title = "Overhead Mixing Cloud",
                    wallOrCorner = "Ceiling Above Mix Position",
                    coordinatesText = "Centered at $cloudCenterInches in from front wall, 4 in drop mounts",
                    dimensionsText = "48 × 72 × 4 in",
                    targetBands = "200 Hz – 8 kHz",
                    diyOption = "Lightweight timber frame + 4 in mineral wool suspended on eye-bolts",
                    commercialOption = "Auralex ProCloud / Vicoustic VicPattern Cloud",
                    expectedRt60DeltaSeconds = -0.06f,
                ),
                TreatmentPlacement(
                    id = "phys-4",
                    priority = 4,
                    title = "Rear Wall Hybrid Absorption / QRD Diffuser",
                    wallOrCorner = "Rear Wall Center",
                    coordinatesText = "Centered at ${(room.widthFt * 6f).toInt()} in width, 36 in–78 in height",
                    dimensionsText = "48 × 48 × 4 in",
                    targetBands = "500 Hz – 8 kHz",
                    diyOption = "2D Quadratic Residue Wood Diffuser over 2 in mineral wool backing",
                    commercialOption = "GIK Gotham N23 5-inch QRD / Vicoustic Multifuser",
                    expectedRt60DeltaSeconds = -0.04f,
                ),
            )

        val summary =
            "Prioritized 4-zone treatment blueprint calibrated to ${fmt1(room.lengthFt)} × " +
                "${fmt1(room.widthFt)} × ${fmt1(room.heightFt)} ft (${room.purpose.displayName}). " +
                "Targets 63–125 Hz boundary pressure build-up and ${fmt1(leftStrike?.delayMs ?: 4.2f)} ms " +
                "side-wall comb filtering."

        return TreatmentPlan(
            id = UUID.randomUUID().toString(),
            roomId = room.id,
            roomName = room.name,
            createdAtEpochMs = System.currentTimeMillis(),
            providerLabel = "Physics Acoustic Solver (Offline Preview)",
            summary = summary,
            placements = placements,
            rawJson = inputJson,
        )
    }

    private fun buildPrompt(
        payloadJson: String,
        photoCount: Int,
    ): String =
        """
        You are an acoustic studio engineer. Analyze the attached $photoCount room photos
        and the measured acoustic JSON below.
        Return ONLY valid JSON matching this schema:
        {
          "summary": "2-sentence overview",
          "placements": [
            {
              "priority": 1,
              "title": "...",
              "wallOrCorner": "...",
              "coordinatesText": "exact inch coordinates from front/left wall and height",
              "dimensionsText": "W x H x D inches",
              "targetBands": "Hz range",
              "diyOption": "specific mineral wool/fiberglass build",
              "commercialOption": "specific acoustic product",
              "expectedRt60DeltaSeconds": -0.12
            }
          ]
        }
        Acoustic Data:
        $payloadJson
        """.trimIndent()

    private fun extractJsonBlock(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return raw.substring(start, end + 1)
    }

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

    private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
}
