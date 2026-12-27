package com.northfield.echoroom.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.northfield.echoroom.domain.BandDecayMetrics
import com.northfield.echoroom.domain.ReflectionStrike
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.ui.theme.TerracottaRayAccent
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun OctaveTargetBandChart(
    bandMetrics: List<BandDecayMetrics>,
    selectedIndex: Int,
    targetMinRt60: Float,
    targetMaxRt60: Float,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalConfiguration.current.fontScale.coerceIn(1f, 1.5f)
    val monoLabelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant, fontSize = 10.sp)

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height((176f * fontScale).dp)
                .semantics { contentDescription = "Octave-band RT60 bar chart with target acoustic corridor" },
    ) {
        if (bandMetrics.isEmpty()) return@Canvas
        val sampleMeasure = textMeasurer.measure("8.88", monoLabelStyle)
        val labelH = sampleMeasure.size.height.toFloat()
        val padTop = (labelH + 6.dp.toPx()).coerceAtLeast(18.dp.toPx())
        val padBottom = (labelH + 10.dp.toPx()).coerceAtLeast(26.dp.toPx())
        val chartH = (size.height - padTop - padBottom).coerceAtLeast(24f)
        val maxScale = (maxOf(1.2f, bandMetrics.maxOf { it.rt60Seconds } * 1.15f)).coerceAtMost(2.5f)

        // Target RT60 corridor band
        val yTargetTop = padTop + chartH * (1f - (targetMaxRt60 / maxScale).coerceIn(0f, 1f))
        val yTargetBot = padTop + chartH * (1f - (targetMinRt60 / maxScale).coerceIn(0f, 1f))
        drawRect(
            color = scheme.secondary.copy(alpha = 0.16f),
            topLeft = Offset(0f, yTargetTop),
            size = Size(size.width, (yTargetBot - yTargetTop).coerceAtLeast(4f)),
        )

        val slotW = size.width / bandMetrics.size.toFloat()
        val barW = (slotW * 0.56f).coerceAtLeast(14f)

        bandMetrics.forEachIndexed { idx, band ->
            val ratio = (band.rt60Seconds / maxScale).coerceIn(0.04f, 1f)
            val barH = chartH * ratio
            val x = idx * slotW + (slotW - barW) / 2f
            val y = padTop + chartH - barH
            val inTarget = band.rt60Seconds in targetMinRt60..targetMaxRt60
            val isSelected = idx == selectedIndex
            val barColor =
                when {
                    isSelected -> TerracottaRayAccent
                    inTarget -> scheme.secondary
                    else -> scheme.primary.copy(alpha = 0.72f)
                }

            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            )
            if (isSelected) {
                drawRoundRect(
                    color = scheme.onSurface,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            drawCenteredText(
                textMeasurer = textMeasurer,
                text = String.format(Locale.US, "%.2f", band.rt60Seconds),
                style = monoLabelStyle.copy(color = if (isSelected) scheme.onSurface else scheme.onSurfaceVariant),
                centerX = x + barW / 2f,
                topY = (y - labelH - 2.dp.toPx()).coerceAtLeast(0f),
            )
            drawCenteredText(
                textMeasurer = textMeasurer,
                text = band.band.label,
                style = monoLabelStyle,
                centerX = x + barW / 2f,
                topY = size.height - labelH - 2.dp.toPx(),
            )
        }
    }
}

@Composable
fun SchroederDecayCurveCanvas(
    curveDb: List<Float>,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalConfiguration.current.fontScale.coerceIn(1f, 1.5f)
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant, fontSize = 10.sp)

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height((132f * fontScale).dp)
                .semantics { contentDescription = "Schroeder backward integration energy decay curve" },
    ) {
        if (curveDb.size < 2) return@Canvas
        val sampleAxis = textMeasurer.measure("-60", axisStyle)
        val padLeft = (sampleAxis.size.width + 8.dp.toPx()).coerceAtLeast(34.dp.toPx())
        val padRight = 10.dp.toPx()
        val padTop = 10.dp.toPx()
        val padBot = (sampleAxis.size.height / 2f + 8.dp.toPx()).coerceAtLeast(16.dp.toPx())
        val plotW = (size.width - padLeft - padRight).coerceAtLeast(24f)
        val plotH = (size.height - padTop - padBot).coerceAtLeast(24f)

        listOf(0f, -20f, -35f, -60f).forEach { dbLevel ->
            val y = padTop + (-dbLevel / 65f).coerceIn(0f, 1f) * plotH
            drawLine(
                color = scheme.outlineVariant.copy(alpha = 0.65f),
                start = Offset(padLeft, y),
                end = Offset(size.width - padRight, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
            )
            drawText(
                textMeasurer = textMeasurer,
                text = "${dbLevel.toInt()}",
                style = axisStyle,
                topLeft = Offset(2.dp.toPx(), y - 7.dp.toPx()),
            )
        }

        val path = Path()
        curveDb.forEachIndexed { idx, db ->
            val x = padLeft + (idx.toFloat() / (curveDb.lastIndex).coerceAtLeast(1)) * plotW
            val y = padTop + (-db / 65f).coerceIn(0f, 1f) * plotH
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = TerracottaRayAccent,
            style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
fun RoomRayTraceCanvas(
    room: RoomDimensions,
    geometry: SpeakerListenerGeometry,
    strikes: List<ReflectionStrike>,
    onGeometryChanged: (SpeakerListenerGeometry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()
    val latestGeom by rememberUpdatedState(geometry)
    var activeHandle by remember { mutableIntStateOf(-1) } // 0=L, 1=R, 2=Listener

    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(280.dp)
                .semantics {
                    contentDescription =
                        "Interactive 2D room mirror-image ray-trace canvas with draggable speakers and listener"
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val bounds = CanvasDragBounds(size.width.toFloat(), size.height.toFloat(), 22.dp.toPx())
                            activeHandle = resolveDragHandle(offset, bounds, latestGeom, 56.dp.toPx())
                        },
                        onDragEnd = { activeHandle = -1 },
                        onDragCancel = { activeHandle = -1 },
                        onDrag = { change, _ ->
                            change.consume()
                            val bounds = CanvasDragBounds(size.width.toFloat(), size.height.toFloat(), 22.dp.toPx())
                            val updated =
                                updateHandleGeometry(
                                    position = change.position,
                                    bounds = bounds,
                                    activeHandle = activeHandle,
                                    geometry = latestGeom,
                                    onSnap = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                                )
                            onGeometryChanged(updated)
                        },
                    )
                },
    ) {
        drawRayTraceScene(
            room = room,
            geometry = geometry,
            strikes = strikes,
            scheme = scheme,
            textMeasurer = textMeasurer,
        )
    }
}

private data class CanvasDragBounds(
    val width: Float,
    val height: Float,
    val pad: Float,
) {
    val rw: Float get() = (width - pad * 2f).coerceAtLeast(40f)
    val rh: Float get() = (height - pad * 2f).coerceAtLeast(40f)
}

private fun resolveDragHandle(
    offset: Offset,
    bounds: CanvasDragBounds,
    geometry: SpeakerListenerGeometry,
    hitRadius: Float,
): Int {
    val pts =
        listOf(
            Offset(
                bounds.pad + geometry.leftSpeakerXNorm * bounds.rw,
                bounds.pad + geometry.leftSpeakerYNorm * bounds.rh,
            ),
            Offset(
                bounds.pad + geometry.rightSpeakerXNorm * bounds.rw,
                bounds.pad + geometry.rightSpeakerYNorm * bounds.rh,
            ),
            Offset(
                bounds.pad + geometry.listenerXNorm * bounds.rw,
                bounds.pad + geometry.listenerYNorm * bounds.rh,
            ),
        )
    val closest = pts.indices.minByOrNull { hypot(pts[it].x - offset.x, pts[it].y - offset.y) }
    val inRange = closest != null && hypot(pts[closest].x - offset.x, pts[closest].y - offset.y) <= hitRadius
    return if (inRange) closest!! else 2
}

private fun updateHandleGeometry(
    position: Offset,
    bounds: CanvasDragBounds,
    activeHandle: Int,
    geometry: SpeakerListenerGeometry,
    onSnap: () -> Unit,
): SpeakerListenerGeometry {
    val nx = ((position.x - bounds.pad) / bounds.rw).coerceIn(0.08f, 0.92f)
    val ny = ((position.y - bounds.pad) / bounds.rh).coerceIn(0.08f, 0.92f)
    val snappedX =
        if (activeHandle == 2 && abs(nx - 0.5f) < 0.025f) {
            onSnap()
            0.5f
        } else {
            nx
        }
    return when (activeHandle) {
        0 -> geometry.copy(leftSpeakerXNorm = snappedX, leftSpeakerYNorm = ny)
        1 -> geometry.copy(rightSpeakerXNorm = snappedX, rightSpeakerYNorm = ny)
        else -> geometry.copy(listenerXNorm = snappedX, listenerYNorm = ny)
    }
}

private fun DrawScope.drawRayTraceScene(
    room: RoomDimensions,
    geometry: SpeakerListenerGeometry,
    strikes: List<ReflectionStrike>,
    scheme: androidx.compose.material3.ColorScheme,
    textMeasurer: TextMeasurer,
) {
    val pad = 22.dp.toPx()
    val rw = (size.width - pad * 2f).coerceAtLeast(40f)
    val rh = (size.height - pad * 2f).coerceAtLeast(40f)

    drawRoomBlueprintGrid(pad, rw, rh, scheme.outlineVariant.copy(alpha = 0.45f))
    drawRect(
        color = scheme.onSurface,
        topLeft = Offset(pad, pad),
        size = Size(rw, rh),
        style = Stroke(width = 2.dp.toPx()),
    )

    val lPt = Offset(pad + geometry.leftSpeakerXNorm * rw, pad + geometry.leftSpeakerYNorm * rh)
    val rPt = Offset(pad + geometry.rightSpeakerXNorm * rw, pad + geometry.rightSpeakerYNorm * rh)
    val mPt = Offset(pad + geometry.listenerXNorm * rw, pad + geometry.listenerYNorm * rh)

    drawLine(scheme.secondary.copy(alpha = 0.7f), lPt, mPt, strokeWidth = 1.8.dp.toPx())
    drawLine(scheme.secondary.copy(alpha = 0.7f), rPt, mPt, strokeWidth = 1.8.dp.toPx())

    strikes.filter { it.isDangerousEarlyReflection }.forEach { strike ->
        val src = if (strike.sourceLabel == "Left") lPt else rPt
        val sx = pad + (strike.strikeXFt / room.widthFt.coerceAtLeast(1f)).coerceIn(0f, 1f) * rw
        val sy = pad + (strike.strikeYFt / room.lengthFt.coerceAtLeast(1f)).coerceIn(0f, 1f) * rh
        val wallPt = Offset(sx, sy)
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
        drawLine(TerracottaRayAccent.copy(alpha = 0.75f), src, wallPt, strokeWidth = 1.6.dp.toPx(), pathEffect = dash)
        drawLine(TerracottaRayAccent.copy(alpha = 0.75f), wallPt, mPt, strokeWidth = 1.6.dp.toPx(), pathEffect = dash)
        drawCircle(color = TerracottaRayAccent, radius = 5.5.dp.toPx(), center = wallPt)
    }

    drawStudioNode(lPt, "L", scheme.tertiary, scheme.onTertiary, textMeasurer)
    drawStudioNode(rPt, "R", scheme.tertiary, scheme.onTertiary, textMeasurer)
    drawStudioNode(mPt, "MIC", scheme.primary, scheme.onPrimary, textMeasurer)
}

private fun DrawScope.drawRoomBlueprintGrid(
    pad: Float,
    rw: Float,
    rh: Float,
    gridColor: Color,
) {
    val cols = 6
    val rows = 6
    for (c in 1 until cols) {
        val x = pad + rw * (c.toFloat() / cols)
        drawLine(gridColor, Offset(x, pad), Offset(x, pad + rh), strokeWidth = 1.dp.toPx())
    }
    for (r in 1 until rows) {
        val y = pad + rh * (r.toFloat() / rows)
        drawLine(gridColor, Offset(pad, y), Offset(pad + rw, y), strokeWidth = 1.dp.toPx())
    }
}

private fun DrawScope.drawStudioNode(
    center: Offset,
    label: String,
    fill: Color,
    textColor: Color,
    textMeasurer: TextMeasurer,
) {
    val r = if (label.length > 1) 16.dp.toPx() else 13.dp.toPx()
    drawCircle(color = fill, radius = r, center = center)
    drawCircle(color = Color.White.copy(alpha = 0.8f), radius = r, center = center, style = Stroke(1.5.dp.toPx()))
    val measured =
        textMeasurer.measure(
            text = label,
            style = TextStyle(color = textColor, fontSize = 10.sp),
        )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(center.x - measured.size.width / 2f, center.y - measured.size.height / 2f),
    )
}

private fun DrawScope.drawCenteredText(
    textMeasurer: TextMeasurer,
    text: String,
    style: TextStyle,
    centerX: Float,
    topY: Float,
) {
    val result = textMeasurer.measure(text = text, style = style)
    drawText(
        textLayoutResult = result,
        topLeft = Offset((centerX - result.size.width / 2f).coerceAtLeast(0f), topY),
    )
}
