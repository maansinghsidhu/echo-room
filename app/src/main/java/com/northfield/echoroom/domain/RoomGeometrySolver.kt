package com.northfield.echoroom.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

object RoomGeometrySolver {
    private const val SPEED_OF_SOUND_FT_PER_SEC = 1125.33f
    private const val EARLY_REFLECTION_MIN_MS = 0.5f
    private const val EARLY_REFLECTION_MAX_MS = 20.0f

    fun solveFirstReflections(
        room: RoomDimensions,
        geometry: SpeakerListenerGeometry,
    ): List<ReflectionStrike> {
        val lx = geometry.listenerXNorm.coerceIn(0.05f, 0.95f) * room.widthFt
        val ly = geometry.listenerYNorm.coerceIn(0.05f, 0.95f) * room.lengthFt

        val speakers =
            listOf(
                "Left" to (
                    geometry.leftSpeakerXNorm.coerceIn(0.05f, 0.95f) * room.widthFt to
                        geometry.leftSpeakerYNorm.coerceIn(0.05f, 0.95f) * room.lengthFt
                ),
                "Right" to (
                    geometry.rightSpeakerXNorm.coerceIn(0.05f, 0.95f) * room.widthFt to
                        geometry.rightSpeakerYNorm.coerceIn(0.05f, 0.95f) * room.lengthFt
                ),
            )

        val strikes = mutableListOf<ReflectionStrike>()
        for ((label, coords) in speakers) {
            val (sx, sy) = coords
            val direct = hypot(lx - sx, ly - sy)

            // Left wall (x = 0)
            strikes +=
                verticalWallStrike(
                    label = label,
                    wallLabel = "Left Wall",
                    wallX = 0f,
                    sx = sx,
                    sy = sy,
                    mirrorX = -sx,
                    mirrorY = sy,
                    lx = lx,
                    ly = ly,
                    direct = direct,
                )

            // Right wall (x = width)
            strikes +=
                verticalWallStrike(
                    label = label,
                    wallLabel = "Right Wall",
                    wallX = room.widthFt,
                    sx = sx,
                    sy = sy,
                    mirrorX = 2f * room.widthFt - sx,
                    mirrorY = sy,
                    lx = lx,
                    ly = ly,
                    direct = direct,
                )

            // Front wall (y = 0)
            strikes +=
                horizontalWallStrike(
                    label = label,
                    wallLabel = "Front Wall",
                    wallY = 0f,
                    sx = sx,
                    sy = sy,
                    mirrorX = sx,
                    mirrorY = -sy,
                    lx = lx,
                    ly = ly,
                    direct = direct,
                )

            // Rear wall (y = length)
            strikes +=
                horizontalWallStrike(
                    label = label,
                    wallLabel = "Rear Wall",
                    wallY = room.lengthFt,
                    sx = sx,
                    sy = sy,
                    mirrorX = sx,
                    mirrorY = 2f * room.lengthFt - sy,
                    lx = lx,
                    ly = ly,
                    direct = direct,
                )
        }
        return strikes
    }

    fun solveModes(
        room: RoomDimensions,
        maxFreqHz: Float = 300f,
    ): List<RoomMode> {
        val len = room.lengthFt.coerceAtLeast(3f)
        val wid = room.widthFt.coerceAtLeast(3f)
        val hgt = room.heightFt.coerceAtLeast(3f)
        val rawModes = mutableListOf<RoomMode>()

        for (p in 0..4) {
            for (q in 0..4) {
                for (r in 0..4) {
                    val nonZero = (if (p > 0) 1 else 0) + (if (q > 0) 1 else 0) + (if (r > 0) 1 else 0)
                    if (nonZero !in 1..2) continue
                    val freq =
                        (SPEED_OF_SOUND_FT_PER_SEC / 2f) *
                            sqrt(
                                (p / len) * (p / len) +
                                    (q / wid) * (q / wid) +
                                    (r / hgt) * (r / hgt),
                            )
                    if (freq <= maxFreqHz) {
                        val type = if (nonZero == 1) ModeType.AXIAL else ModeType.TANGENTIAL
                        rawModes +=
                            RoomMode(
                                orderLabel = "($p,$q,$r)",
                                p = p,
                                q = q,
                                r = r,
                                frequencyHz = freq,
                                modeType = type,
                                isClusteredWarning = false,
                            )
                    }
                }
            }
        }

        val sorted = rawModes.sortedBy { it.frequencyHz }
        return sorted.mapIndexed { idx, mode ->
            val prevClose = idx > 0 && abs(mode.frequencyHz - sorted[idx - 1].frequencyHz) < 5.5f
            val nextClose = idx < sorted.lastIndex && abs(sorted[idx + 1].frequencyHz - mode.frequencyHz) < 5.5f
            mode.copy(isClusteredWarning = prevClose || nextClose)
        }
    }

    fun evaluateModalGrade(modes: List<RoomMode>): String {
        val axialModes = modes.filter { it.modeType == ModeType.AXIAL }
        if (axialModes.isEmpty()) return "B"
        val clusteredCount = axialModes.count { it.isClusteredWarning }
        return when {
            clusteredCount == 0 -> "A"
            clusteredCount <= 2 -> "B"
            clusteredCount <= 4 -> "C"
            else -> "D"
        }
    }

    private fun verticalWallStrike(
        label: String,
        wallLabel: String,
        wallX: Float,
        sx: Float,
        sy: Float,
        mirrorX: Float,
        mirrorY: Float,
        lx: Float,
        ly: Float,
        direct: Float,
    ): ReflectionStrike {
        val denom = (lx - mirrorX).let { if (abs(it) < 1e-4f) 1e-4f else it }
        val t = ((wallX - mirrorX) / denom).coerceIn(0f, 1f)
        val strikeY = mirrorY + t * (ly - mirrorY)
        val reflected = hypot(wallX - sx, strikeY - sy) + hypot(lx - wallX, ly - strikeY)
        val delayMs = ((reflected - direct) * 1000f / SPEED_OF_SOUND_FT_PER_SEC).coerceAtLeast(0f)
        return ReflectionStrike(
            sourceLabel = label,
            wallLabel = wallLabel,
            strikeXFt = wallX,
            strikeYFt = strikeY,
            mirrorSourceXFt = mirrorX,
            mirrorSourceYFt = mirrorY,
            directPathFt = direct,
            reflectedPathFt = reflected,
            delayMs = delayMs,
            isDangerousEarlyReflection = delayMs in EARLY_REFLECTION_MIN_MS..EARLY_REFLECTION_MAX_MS,
        )
    }

    private fun horizontalWallStrike(
        label: String,
        wallLabel: String,
        wallY: Float,
        sx: Float,
        sy: Float,
        mirrorX: Float,
        mirrorY: Float,
        lx: Float,
        ly: Float,
        direct: Float,
    ): ReflectionStrike {
        val denom = (ly - mirrorY).let { if (abs(it) < 1e-4f) 1e-4f else it }
        val t = ((wallY - mirrorY) / denom).coerceIn(0f, 1f)
        val strikeX = mirrorX + t * (lx - mirrorX)
        val reflected = hypot(strikeX - sx, wallY - sy) + hypot(lx - strikeX, ly - wallY)
        val delayMs = ((reflected - direct) * 1000f / SPEED_OF_SOUND_FT_PER_SEC).coerceAtLeast(0f)
        return ReflectionStrike(
            sourceLabel = label,
            wallLabel = wallLabel,
            strikeXFt = strikeX,
            strikeYFt = strikeY,
            mirrorSourceXFt = mirrorX,
            mirrorSourceYFt = mirrorY,
            directPathFt = direct,
            reflectedPathFt = reflected,
            delayMs = delayMs,
            isDangerousEarlyReflection = delayMs in EARLY_REFLECTION_MIN_MS..EARLY_REFLECTION_MAX_MS,
        )
    }
}
