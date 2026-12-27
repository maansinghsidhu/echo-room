package com.northfield.echoroom.domain

import java.util.Locale

object ExportSanitizer {
    private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')

    fun sanitizeCsvCell(raw: String): String {
        val cleaned = raw.replace("\"", "\"\"")
        val firstNonSpace = cleaned.trimStart().firstOrNull()
        val neutralized =
            if (firstNonSpace != null && firstNonSpace in FORMULA_PREFIXES) {
                "'$cleaned"
            } else {
                cleaned
            }
        val needsQuoting =
            neutralized.contains(',') ||
                neutralized.contains('"') ||
                neutralized.contains('\n') ||
                neutralized.contains('\r') ||
                neutralized != cleaned
        return if (needsQuoting) "\"$neutralized\"" else neutralized
    }

    fun buildOctaveCsv(measurement: ImpulseMeasurement): String {
        val sb = StringBuilder()
        sb.appendLine("Room,Source,Mic Profile,Band Hz,RT60 (s),EDT (s),T20 (s),T30 (s),SNR (dB)")
        for (band in measurement.bandMetrics) {
            val row =
                listOf(
                    sanitizeCsvCell(measurement.roomName),
                    sanitizeCsvCell(measurement.sourceLabel),
                    sanitizeCsvCell(measurement.micProfileName),
                    band.band.centerHz.toString(),
                    format2(band.rt60Seconds),
                    format2(band.edtSeconds),
                    format2(band.t20Seconds),
                    format2(band.t30Seconds),
                    format1(band.snrDb),
                ).joinToString(",")
            sb.appendLine(row)
        }
        return sb.toString()
    }

    fun buildRoomModeTextSummary(
        room: RoomDimensions,
        measurement: ImpulseMeasurement?,
        modes: List<RoomMode>,
        strikes: List<ReflectionStrike>,
    ): String {
        val sb = StringBuilder()
        sb.appendLine("EchoRoom Acoustic Brief — ${room.name}")
        sb.appendLine(
            "Dimensions: ${format1(room.lengthFt)} ft L × ${format1(room.widthFt)} ft W × " +
                "${format1(room.heightFt)} ft H (${room.purpose.displayName})",
        )
        if (measurement != null) {
            sb.appendLine(
                "Avg RT60: ${format2(measurement.averageRt60Seconds)}s | Modal Grade: ${measurement.modalGrade}",
            )
            sb.appendLine(
                measurement.bandMetrics.joinToString(" | ") {
                    "${it.band.label}Hz: ${format2(it.rt60Seconds)}s"
                },
            )
        }
        sb.appendLine("\nPriority First-Reflection Panel Coordinates:")
        strikes.filter { it.isDangerousEarlyReflection }.take(4).forEach { s ->
            sb.appendLine(
                "- ${s.sourceLabel} -> ${s.wallLabel} @ (${format1(s.strikeXFt)} ft, " +
                    "${format1(s.strikeYFt)} ft) | +${format1(s.delayMs)} ms",
            )
        }
        sb.appendLine("\nPrimary Axial Modes (< 200 Hz):")
        modes.filter { it.modeType == ModeType.AXIAL && it.frequencyHz <= 200f }.take(8).forEach { m ->
            val warn = if (m.isClusteredWarning) " [CLUSTERED]" else ""
            sb.appendLine("- ${m.orderLabel}: ${format1(m.frequencyHz)} Hz$warn")
        }
        return sb.toString()
    }

    private fun format1(v: Float): String = String.format(Locale.US, "%.1f", v)

    private fun format2(v: Float): String = String.format(Locale.US, "%.2f", v)
}
