package com.northfield.echoroom.domain

object MicCalibrationParser {
    const val MAX_FILE_BYTES = 2 * 1024 * 1024
    const val MAX_LINES = 50_000
    const val MAX_POINTS = 10_000
    private val COMMENT_PREFIXES = listOf("*", "#", "\"", ";")
    private val DELIMITER_REGEX = Regex("[,;\\s\\t]+")

    fun parse(
        fileName: String,
        rawText: String,
    ): Result<MicCalibrationCurve> {
        if (rawText.length > MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("Calibration file exceeds 2 MB limit."))
        }

        val points = ArrayList<CalibrationPoint>(256)
        var lineOverflow = false
        var lineCount = 0
        for (line in rawText.lineSequence()) {
            lineCount++
            if (lineCount > MAX_LINES) {
                lineOverflow = true
                break
            }
            val point = parsePointRow(line)
            if (point != null && points.size < MAX_POINTS) {
                points += point
            }
        }

        return when {
            lineOverflow ->
                Result.failure(IllegalArgumentException("Calibration file exceeds $MAX_LINES lines."))
            points.size < 3 ->
                Result.failure(
                    IllegalArgumentException("Expected at least 3 valid frequency/dB rows in calibration file."),
                )
            else ->
                Result.success(
                    MicCalibrationCurve(
                        name = fileName.ifBlank { "External Measurement Mic" },
                        points = points.sortedBy { it.frequencyHz },
                    ),
                )
        }
    }

    private fun parsePointRow(rawLine: String): CalibrationPoint? {
        val trimmed = rawLine.trim()
        val isComment = trimmed.isEmpty() || COMMENT_PREFIXES.any { trimmed.startsWith(it) }
        if (isComment) return null

        val tokens = trimmed.split(DELIMITER_REGEX).filter { it.isNotEmpty() }
        if (tokens.size < 2) return null

        val freq = tokens[0].toFloatOrNull()
        val offset = tokens[1].toFloatOrNull()
        val validNumbers =
            freq != null && offset != null && freq.isFinite() && offset.isFinite()
        val inBounds = validNumbers && freq!! in 5f..24000f && offset!! in -35f..35f
        return if (inBounds) CalibrationPoint(freq!!, offset!!) else null
    }
}
