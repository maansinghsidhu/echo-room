package com.northfield.echoroom.audio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.ModeType
import com.northfield.echoroom.domain.ReflectionStrike
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomMode
import com.northfield.echoroom.domain.TreatmentPlan
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class AcousticReportInput(
    val room: RoomDimensions,
    val measurement: ImpulseMeasurement?,
    val modes: List<RoomMode>,
    val strikes: List<ReflectionStrike>,
    val plan: TreatmentPlan?,
)

object AcousticPdfReportWriter {
    fun generateReportPdf(
        context: Context,
        input: AcousticReportInput,
    ): File {
        val room = input.room
        val measurement = input.measurement
        val modes = input.modes
        val strikes = input.strikes
        val plan = input.plan
        val outDir = File(context.cacheDir, "echoroom_exports").apply { mkdirs() }
        val safeName = room.name.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32)
        val file = File(outDir, "EchoRoom_Report_$safeName.pdf")

        val doc = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas

            drawHeader(canvas, room, measurement)
            var cursorY = 128f
            if (measurement != null) {
                cursorY = drawOctaveChartAndTable(canvas, measurement, cursorY)
            }
            cursorY = drawReflectionAndModes(canvas, strikes, modes, cursorY + 14f)
            if (plan != null && cursorY < 760f) {
                drawTreatmentSummary(canvas, plan, cursorY + 12f)
            }

            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    private fun drawHeader(
        canvas: Canvas,
        room: RoomDimensions,
        measurement: ImpulseMeasurement?,
    ) {
        val bgPaint = Paint().apply { color = Color.rgb(244, 242, 237) }
        canvas.drawRect(0f, 0f, 595f, 842f, bgPaint)

        val accentPaint = Paint().apply { color = Color.rgb(185, 68, 34) }
        canvas.drawRect(0f, 0f, 595f, 8f, accentPaint)

        val titlePaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(25, 28, 25)
                textSize = 20f
                isFakeBoldText = true
            }
        val subPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(70, 76, 70)
                textSize = 11f
            }

        canvas.drawText("EchoRoom Acoustic Report", 36f, 44f, titlePaint)
        canvas.drawText(
            "${room.name} | ${fmt1(room.lengthFt)} x ${fmt1(room.widthFt)} x ${fmt1(room.heightFt)} ft | " +
                room.purpose.displayName,
            36f,
            64f,
            subPaint,
        )
        val summaryLine =
            if (measurement != null) {
                "Average RT60: ${fmt2(measurement.averageRt60Seconds)}s | Modal Grade: ${measurement.modalGrade} | " +
                    "Mic: ${measurement.micProfileName}"
            } else {
                "Theoretical Room Geometry & Standing-Wave Audit"
            }
        canvas.drawText(summaryLine, 36f, 82f, subPaint)

        val linePaint =
            Paint().apply {
                color = Color.rgb(199, 195, 184)
                strokeWidth = 1f
            }
        canvas.drawLine(36f, 96f, 559f, 96f, linePaint)
    }

    private fun drawOctaveChartAndTable(
        canvas: Canvas,
        measurement: ImpulseMeasurement,
        startY: Float,
    ): Float {
        val heading =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(25, 28, 25)
                textSize = 13f
                isFakeBoldText = true
            }
        val mono =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(45, 50, 45)
                textSize = 9.5f
            }
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(58, 107, 92) }
        val warnBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(217, 93, 57) }

        canvas.drawText("Octave-Band RT60 / EDT / T20 / T30", 36f, startY, heading)
        var y = startY + 20f
        val chartBaseY = y + 90f
        val colWidth = 60f

        measurement.bandMetrics.forEachIndexed { idx, band ->
            val x = 44f + idx * colWidth
            val h = (band.rt60Seconds / 1.4f * 78f).coerceIn(6f, 78f)
            val paint = if (band.rt60Seconds > 0.55f) warnBarPaint else barPaint
            canvas.drawRect(x, chartBaseY - h, x + 28f, chartBaseY, paint)
            canvas.drawText("${band.band.label}Hz", x, chartBaseY + 14f, mono)
            canvas.drawText("${fmt2(band.rt60Seconds)}s", x, chartBaseY - h - 4f, mono)
        }

        y = chartBaseY + 34f
        val tableHeading =
            Paint(heading).apply {
                textSize = 10f
            }
        canvas.drawText("Band       RT60      EDT       T20       T30       SNR", 36f, y, tableHeading)
        y += 14f
        measurement.bandMetrics.forEach { b ->
            val row =
                String.format(
                    Locale.US,
                    "%-7s    %.2fs     %.2fs     %.2fs     %.2fs     %.0f dB",
                    "${b.band.label} Hz",
                    b.rt60Seconds,
                    b.edtSeconds,
                    b.t20Seconds,
                    b.t30Seconds,
                    b.snrDb,
                )
            canvas.drawText(row, 36f, y, mono)
            y += 13f
        }
        return y
    }

    private fun drawReflectionAndModes(
        canvas: Canvas,
        strikes: List<ReflectionStrike>,
        modes: List<RoomMode>,
        startY: Float,
    ): Float {
        val heading =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(25, 28, 25)
                textSize = 13f
                isFakeBoldText = true
            }
        val body =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(45, 50, 45)
                textSize = 9.5f
            }

        var y = startY
        canvas.drawText("First-Reflection Panel Strike Points", 36f, y, heading)
        y += 16f
        strikes.filter { it.isDangerousEarlyReflection }.take(6).forEach { s ->
            canvas.drawText(
                "${s.sourceLabel} -> ${s.wallLabel}: (${fmt1(s.strikeXFt)} ft, ${fmt1(s.strikeYFt)} ft) | " +
                    "Delay +${fmt1(s.delayMs)} ms",
                36f,
                y,
                body,
            )
            y += 13f
        }

        y += 10f
        canvas.drawText("Primary Axial Standing-Wave Modes", 36f, y, heading)
        y += 16f
        modes.filter { it.modeType == ModeType.AXIAL }.take(6).forEach { m ->
            val flag = if (m.isClusteredWarning) " [CLUSTER WARNING]" else ""
            canvas.drawText("${m.orderLabel}: ${fmt1(m.frequencyHz)} Hz$flag", 36f, y, body)
            y += 13f
        }
        return y
    }

    private fun drawTreatmentSummary(
        canvas: Canvas,
        plan: TreatmentPlan,
        startY: Float,
    ) {
        val heading =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(185, 68, 34)
                textSize = 12f
                isFakeBoldText = true
            }
        val body =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(45, 50, 45)
                textSize = 9.5f
            }
        var y = startY
        canvas.drawText("Acoustic Treatment Plan (${plan.providerLabel})", 36f, y, heading)
        y += 15f
        plan.placements.take(4).forEach { p ->
            if (y < 820f) {
                canvas.drawText(
                    "#${p.priority} ${p.title} @ ${p.coordinatesText} (${p.dimensionsText})",
                    36f,
                    y,
                    body,
                )
                y += 13f
            }
        }
    }

    private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

    private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
}
