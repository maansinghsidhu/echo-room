package com.northfield.echoroom

import com.northfield.echoroom.domain.AcousticDspEngine
import com.northfield.echoroom.domain.CalibrationPoint
import com.northfield.echoroom.domain.MicCalibrationCurve
import com.northfield.echoroom.domain.OctaveBand
import com.northfield.echoroom.domain.RoomDimensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AcousticDspEngineTest {
    @Test
    fun generateSweepWavBytesHasValidRiffHeader() {
        val wav = AcousticDspEngine.generateSweepWavBytes(sampleRate = 48000, durationSeconds = 1.0f)
        assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
        assertEquals(44 + 48000 * 2, wav.size)
    }

    @Test
    fun synthesizeAndAnalyzeImpulseComputesEightOctaveBands() {
        val room = RoomDimensions(lengthFt = 16f, widthFt = 12f, heightFt = 8.5f, sabineAbsorptionAlpha = 0.25f)
        val ir = AcousticDspEngine.synthesizeStudioImpulse(room)
        val bands = AcousticDspEngine.analyzeImpulseResponse(ir)

        assertEquals(OctaveBand.entries.size, bands.size)
        bands.forEach { metric ->
            assertTrue("RT60 finite & in range for ${metric.band}", metric.rt60Seconds in 0.08f..4.5f)
            assertTrue("EDT finite & positive for ${metric.band}", metric.edtSeconds in 0.08f..4.5f)
            assertTrue("T20 finite & positive for ${metric.band}", metric.t20Seconds in 0.08f..4.5f)
            assertTrue("T30 finite & positive for ${metric.band}", metric.t30Seconds in 0.08f..4.5f)
            assertTrue("Schroeder curve has points", metric.schroederCurveDb.size >= 16)
            assertTrue("Schroeder starts near 0 dB", metric.schroederCurveDb.first() >= -2f)
        }
    }

    @Test
    fun deconvolveRecordedSweepRecoversImpulsePeak() {
        val sweep = AcousticDspEngine.generateLogSineSweepPcm(sampleRate = 48000, durationSeconds = 0.6f)
        val delaySamples = 480
        val recorded = FloatArray(sweep.size + delaySamples + 1024)
        for (i in sweep.indices) {
            recorded[i + delaySamples] = sweep[i] / Short.MAX_VALUE.toFloat()
        }
        val ir = AcousticDspEngine.deconvolveRecordedSweep(recorded, sampleRate = 48000, durationSeconds = 0.6f)
        assertTrue(ir.isNotEmpty())
        assertTrue("Impulse peak normalized near 1.0", kotlin.math.abs(ir[0]) >= 0.9f)
    }

    @Test
    fun calibrationInterpolationLinearlyInterpolatesAndClamps() {
        val curve =
            MicCalibrationCurve(
                name = "UMIK-1",
                points =
                    listOf(
                        CalibrationPoint(100f, -2.0f),
                        CalibrationPoint(1000f, 0.0f),
                        CalibrationPoint(10000f, 4.0f),
                    ),
            )
        assertEquals(-2.0f, AcousticDspEngine.interpolateCalibrationOffset(curve, 20f), 0.01f)
        assertEquals(-1.0f, AcousticDspEngine.interpolateCalibrationOffset(curve, 550f), 0.01f)
        assertEquals(4.0f, AcousticDspEngine.interpolateCalibrationOffset(curve, 18000f), 0.01f)
    }
}
