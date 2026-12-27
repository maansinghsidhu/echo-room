package com.northfield.echoroom

import com.northfield.echoroom.domain.ModeType
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomGeometrySolver
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomGeometrySolverTest {
    @Test
    fun firstReflectionSolverComputesEightWallStrikesAndEarlyDelay() {
        val room = RoomDimensions(lengthFt = 16f, widthFt = 12f, heightFt = 8.5f)
        val geom =
            SpeakerListenerGeometry(
                leftSpeakerXNorm = 0.25f,
                leftSpeakerYNorm = 0.20f,
                rightSpeakerXNorm = 0.75f,
                rightSpeakerYNorm = 0.20f,
                listenerXNorm = 0.50f,
                listenerYNorm = 0.55f,
            )

        val strikes = RoomGeometrySolver.solveFirstReflections(room, geom)
        assertEquals(8, strikes.size)
        assertTrue(strikes.all { it.reflectedPathFt >= it.directPathFt })
        assertTrue(strikes.any { it.isDangerousEarlyReflection && it.delayMs in 0.5f..20f })
    }

    @Test
    fun standingWaveSolverComputesExactPrimaryAxialMode() {
        val room = RoomDimensions(lengthFt = 15.0f, widthFt = 11.0f, heightFt = 8.0f)
        val modes = RoomGeometrySolver.solveModes(room, maxFreqHz = 300f)
        val lengthFundamental = modes.firstOrNull { it.p == 1 && it.q == 0 && it.r == 0 }
        assertNotNull(lengthFundamental)
        assertEquals(ModeType.AXIAL, lengthFundamental!!.modeType)
        // c / (2 * 15) = 1125.33 / 30 = 37.51 Hz
        assertEquals(37.51f, lengthFundamental.frequencyHz, 0.2f)

        val grade = RoomGeometrySolver.evaluateModalGrade(modes)
        assertTrue(grade in listOf("A", "B", "C", "D"))
    }
}
