package com.northfield.echoroom.domain

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sqrt

private data class WallStrikeInput(
    val sourceLabel: String,
    val wallLabel: String,
    val sx: Float,
    val sy: Float,
    val lx: Float,
    val ly: Float,
    val direct: Float,
)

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
            val input =
                WallStrikeInput(
                    sourceLabel = label,
                    wallLabel = "",
                    sx = sx,
                    sy = sy,
                    lx = lx,
                    ly = ly,
                    direct = hypot(lx - sx, ly - sy),
                )
            strikes += verticalWallStrike(input.copy(wallLabel = "Left Wall"), wallX = 0f, mirrorX = -sx)
            strikes +=
                verticalWallStrike(
                    input.copy(wallLabel = "Right Wall"),
                    wallX = room.widthFt,
                    mirrorX = 2f * room.widthFt - sx,
                )
            strikes += horizontalWallStrike(input.copy(wallLabel = "Front Wall"), wallY = 0f, mirrorY = -sy)
            strikes +=
                horizontalWallStrike(
                    input.copy(wallLabel = "Rear Wall"),
                    wallY = room.lengthFt,
                    mirrorY = 2f * room.lengthFt - sy,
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
        val rawModes =
            (0..4).flatMap { p ->
                (0..4).flatMap { q ->
                    (0..4).mapNotNull { r ->
                        buildRoomModeOrNull(p, q, r, room, maxFreqHz)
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

    private fun buildRoomModeOrNull(
        p: Int,
        q: Int,
        r: Int,
        room: RoomDimensions,
        maxFreqHz: Float,
    ): RoomMode? {
        val len = room.lengthFt.coerceAtLeast(3f)
        val wid = room.widthFt.coerceAtLeast(3f)
        val hgt = room.heightFt.coerceAtLeast(3f)
        val nonZero = (if (p > 0) 1 else 0) + (if (q > 0) 1 else 0) + (if (r > 0) 1 else 0)
        val freq =
            if (nonZero in 1..2) {
                (SPEED_OF_SOUND_FT_PER_SEC / 2f) *
                    sqrt((p / len) * (p / len) + (q / wid) * (q / wid) + (r / hgt) * (r / hgt))
            } else {
                Float.MAX_VALUE
            }
        return if (freq <= maxFreqHz) {
            RoomMode(
                orderLabel = "($p,$q,$r)",
                p = p,
                q = q,
                r = r,
                frequencyHz = freq,
                modeType = if (nonZero == 1) ModeType.AXIAL else ModeType.TANGENTIAL,
                isClusteredWarning = false,
            )
        } else {
            null
        }
    }

    private fun verticalWallStrike(
        input: WallStrikeInput,
        wallX: Float,
        mirrorX: Float,
    ): ReflectionStrike {
        val mirrorY = input.sy
        val denom = (input.lx - mirrorX).let { if (abs(it) < 1e-4f) 1e-4f else it }
        val t = ((wallX - mirrorX) / denom).coerceIn(0f, 1f)
        val strikeY = mirrorY + t * (input.ly - mirrorY)
        val reflected = hypot(wallX - input.sx, strikeY - input.sy) + hypot(input.lx - wallX, input.ly - strikeY)
        val delayMs = ((reflected - input.direct) * 1000f / SPEED_OF_SOUND_FT_PER_SEC).coerceAtLeast(0f)
        return ReflectionStrike(
            sourceLabel = input.sourceLabel,
            wallLabel = input.wallLabel,
            strikeXFt = wallX,
            strikeYFt = strikeY,
            mirrorSourceXFt = mirrorX,
            mirrorSourceYFt = mirrorY,
            directPathFt = input.direct,
            reflectedPathFt = reflected,
            delayMs = delayMs,
            isDangerousEarlyReflection = delayMs in EARLY_REFLECTION_MIN_MS..EARLY_REFLECTION_MAX_MS,
        )
    }

    private fun horizontalWallStrike(
        input: WallStrikeInput,
        wallY: Float,
        mirrorY: Float,
    ): ReflectionStrike {
        val mirrorX = input.sx
        val denom = (input.ly - mirrorY).let { if (abs(it) < 1e-4f) 1e-4f else it }
        val t = ((wallY - mirrorY) / denom).coerceIn(0f, 1f)
        val strikeX = mirrorX + t * (input.lx - mirrorX)
        val reflected = hypot(strikeX - input.sx, wallY - input.sy) + hypot(input.lx - strikeX, input.ly - wallY)
        val delayMs = ((reflected - input.direct) * 1000f / SPEED_OF_SOUND_FT_PER_SEC).coerceAtLeast(0f)
        return ReflectionStrike(
            sourceLabel = input.sourceLabel,
            wallLabel = input.wallLabel,
            strikeXFt = strikeX,
            strikeYFt = wallY,
            mirrorSourceXFt = mirrorX,
            mirrorSourceYFt = mirrorY,
            directPathFt = input.direct,
            reflectedPathFt = reflected,
            delayMs = delayMs,
            isDangerousEarlyReflection = delayMs in EARLY_REFLECTION_MIN_MS..EARLY_REFLECTION_MAX_MS,
        )
    }
}
