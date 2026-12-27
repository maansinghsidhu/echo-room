package com.northfield.echoroom

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.northfield.echoroom.billing.BillingEntitlementManager
import com.northfield.echoroom.cloud.FirebaseTreatmentAiService
import com.northfield.echoroom.domain.AcousticDspEngine
import com.northfield.echoroom.domain.ExportSanitizer
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.MicCalibrationParser
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomGeometrySolver
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MicCalibrationAndExportTest {
    @Test
    fun parsesValidCalibrationFileAndRejectsTinyInput() {
        val sampleCal =
            """
            * UMIK-1 Calibration File
            "Sens Factor = -1.2 dB"
            20.0   -1.8   0.0
            100.0  -0.4   0.0
            1000.0  0.1   0.0
            10000.0 1.9   0.0
            """.trimIndent()
        val ok = MicCalibrationParser.parse("umik1.cal", sampleCal)
        assertTrue(ok.isSuccess)
        assertEquals(4, ok.getOrThrow().points.size)

        val bad = MicCalibrationParser.parse("bad.cal", "* header only\n100 0.0")
        assertTrue(bad.isFailure)
    }

    @Test
    fun csvSanitizerNeutralizesFormulaInjectionCells() {
        assertEquals("\"'=cmd|'/C calc'!A0\"", ExportSanitizer.sanitizeCsvCell("=cmd|'/C calc'!A0"))
        assertEquals("\"'+SUM(A1:A2)\"", ExportSanitizer.sanitizeCsvCell("+SUM(A1:A2)"))
        assertEquals("\"'-1+1\"", ExportSanitizer.sanitizeCsvCell("-1+1"))
        assertEquals("\"'@IMPORTXML\"", ExportSanitizer.sanitizeCsvCell("@IMPORTXML"))
        assertEquals("\"' =SUM(1,2)\"", ExportSanitizer.sanitizeCsvCell(" =SUM(1,2)"))
        assertEquals("\"row1\rrow2\"", ExportSanitizer.sanitizeCsvCell("row1\rrow2"))

        val room = RoomDimensions(name = "=MaliciousRoom")
        val bands = AcousticDspEngine.analyzeImpulseResponse(AcousticDspEngine.synthesizeStudioImpulse(room))
        val measurement =
            ImpulseMeasurement(
                id = "m1",
                roomId = room.id,
                roomName = room.name,
                timestampEpochMs = 1L,
                sourceLabel = "Sweep",
                micProfileName = "Internal",
                usedUnprocessedSource = true,
                bandMetrics = bands,
                averageRt60Seconds = 0.35f,
                modalGrade = "A",
            )
        val csv = ExportSanitizer.buildOctaveCsv(measurement)
        assertTrue(csv.contains("\"'=MaliciousRoom\""))
        assertTrue(csv.contains(",63,"))
        assertTrue(csv.contains(",8000,"))
    }

    @Test
    fun aiTreatmentFallbackGeneratesDeterministicPlacementsWithoutFirebase() =
        runTest {
            val app = ApplicationProvider.getApplicationContext<Application>()
            val service = FirebaseTreatmentAiService(app)
            val room = RoomDimensions()
            val strikes = RoomGeometrySolver.solveFirstReflections(room, SpeakerListenerGeometry())
            val plan = service.generateTreatmentPlan(room, null, strikes, emptyList())
            assertTrue(plan.placements.size >= 4)
            assertTrue(plan.summary.isNotBlank())
        }

    @Test
    fun billingPreviewToggleTransitionsEntitlementState() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val billing = BillingEntitlementManager(app)
        assertFalse(billing.state.value.isProActive)
        billing.setPreviewPro(true)
        assertTrue(billing.state.value.isProActive)
        assertTrue(billing.state.value.isPreviewPro)
        billing.setPreviewPro(false)
        assertFalse(billing.state.value.isProActive)
    }
}
