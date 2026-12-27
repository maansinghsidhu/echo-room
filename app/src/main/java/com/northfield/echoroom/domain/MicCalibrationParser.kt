package com.northfield.echoroom.domain

object MicCalibrationParser {
    const val MAX_FILE_BYTES = 2 * 1024 * 1024
    const val MAX_LINES = 50_000
    const val MAX_POINTS = 10_000

    fun parse(
        fileName: String,
        rawText: String,
    ): Result<MicCalibrationCurve> {
        if (rawText.length > MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("Calibration file exceeds 2 MB limit."))
        }

        val points = ArrayList<CalibrationPoint>(256)
        var lineCount = 0
        rawText.lineSequence().forEach { line ->
            lineCount++
            if (lineCount > MAX_LINES) {
                return Result.failure(IllegalArgumentException("Calibration file exceeds $MAX_LINES lines."))
            }
            val trimmed = line.trim()
            if (trimmed.isEmpty() ||
                trimmed.startsWith("*") ||
                trimmed.startsWith("#") ||
                trimmed.startsWith("\"") ||
                trimmed.startsWith(";")
            ) {
                return@forEach
            }
            val tokens = trimmed.split(Regex("[,;\\s\\t]+")).filter { it.isNotEmpty() }
            if (tokens.size >= 2) {
                val freq = tokens[0].toFloatOrNull()
                val offset = tokens[1].toFloatOrNull()
                if (freq != null &&
                    offset != null &&
                    freq.isFinite() &&
                    offset.isFinite() &&
                    freq in 5f..24000f &&
                    offset in -35f..35f
                ) {
                    if (points.size < MAX_POINTS) {
                        points += CalibrationPoint(freq, offset)
                    }
                }
            }
        }

        if (points.size < 3) {
            return Result.failure(
                IllegalArgumentException("Expected at least 3 valid frequency/dB rows in calibration file."),
            )
        }
        return Result.success(
            MicCalibrationCurve(
                name = fileName.ifBlank { "External Measurement Mic" },
                points = points.sortedBy { it.frequencyHz },
            ),
        )
    }
}
