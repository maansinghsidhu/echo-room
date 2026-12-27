package com.northfield.echoroom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.R
import com.northfield.echoroom.domain.AcousticDspEngine
import com.northfield.echoroom.domain.ModeType
import com.northfield.echoroom.domain.ReflectionStrike
import com.northfield.echoroom.domain.RoomDimensions
import com.northfield.echoroom.domain.RoomMode
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.components.RoomRayTraceCanvas
import com.northfield.echoroom.ui.labelRes
import com.northfield.echoroom.ui.theme.MonoTabularStyle
import java.util.Locale

@Composable
fun RoomRayTraceScreen(
    state: EchoRoomUiState,
    onUpdateRoom: (
        lengthFt: Float?,
        widthFt: Float?,
        heightFt: Float?,
        purpose: RoomPurpose?,
        alpha: Float?,
    ) -> Unit,
    onGeometryChange: (SpeakerListenerGeometry) -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metric = state.preferences.useMetricUnits
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            RayTraceInteractiveCard(
                room = state.activeRoom,
                geometry = state.activeGeometry,
                strikes = state.reflectionStrikes,
                modalGrade = state.modalGrade,
                onGeometryChange = onGeometryChange,
            )
        }

        item {
            FirstReflectionStrikesCard(
                strikes = state.reflectionStrikes,
                metric = metric,
            )
        }

        item {
            StandingWaveModesCard(
                modes = state.roomModes,
                modalGrade = state.modalGrade,
            )
        }

        item {
            RoomDimensionControlsCard(
                room = state.activeRoom,
                geometry = state.activeGeometry,
                metric = metric,
                isPro = state.entitlement.isProActive,
                onUpdateRoom = onUpdateRoom,
                onGeometryChange = onGeometryChange,
                onOpenPaywall = onOpenPaywall,
            )
        }

        item {
            MultiRoomComparisonCard(
                state = state,
                onOpenPaywall = onOpenPaywall,
            )
        }
    }
}

@Composable
private fun RayTraceInteractiveCard(
    room: RoomDimensions,
    geometry: SpeakerListenerGeometry,
    strikes: List<ReflectionStrike>,
    modalGrade: String,
    onGeometryChange: (SpeakerListenerGeometry) -> Unit,
) {
    val sabineEst = AcousticDspEngine.calculateSabineRt60(room)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_raytrace_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.raytrace_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text = stringResource(R.string.raytrace_grade_chip, modalGrade, fmt2(sabineEst)),
                            style = MonoTabularStyle,
                        )
                    },
                )
            }

            RoomRayTraceCanvas(
                room = room,
                geometry = geometry,
                strikes = strikes,
                onGeometryChanged = onGeometryChange,
                modifier = Modifier.testTag("canvas_room_raytrace"),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomDimensionControlsCard(
    room: RoomDimensions,
    geometry: SpeakerListenerGeometry,
    metric: Boolean,
    isPro: Boolean,
    onUpdateRoom: (Float?, Float?, Float?, RoomPurpose?, Float?) -> Unit,
    onGeometryChange: (SpeakerListenerGeometry) -> Unit,
    onOpenPaywall: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.label_room_geometry), style = MaterialTheme.typography.titleMedium)

            DimensionSlider(
                label = stringResource(R.string.label_dim_length),
                valueText = formatDim(room.lengthFt, metric),
                value = room.lengthFt,
                range = 8f..40f,
                tag = "slider_room_length",
                onChange = { onUpdateRoom(it, null, null, null, null) },
            )
            DimensionSlider(
                label = stringResource(R.string.label_dim_width),
                valueText = formatDim(room.widthFt, metric),
                value = room.widthFt,
                range = 7f..32f,
                tag = "slider_room_width",
                onChange = { onUpdateRoom(null, it, null, null, null) },
            )
            DimensionSlider(
                label = stringResource(R.string.label_dim_ceiling),
                valueText = formatDim(room.heightFt, metric),
                value = room.heightFt,
                range = 7f..18f,
                tag = "slider_room_height",
                onChange = { onUpdateRoom(null, null, it, null, null) },
            )
            DimensionSlider(
                label = stringResource(R.string.label_listener_depth),
                valueText = "${(geometry.listenerYNorm * 100).toInt()}%",
                value = geometry.listenerYNorm,
                range = 0.28f..0.85f,
                tag = "slider_listener_depth",
                onChange = { onGeometryChange(geometry.copy(listenerYNorm = it)) },
            )

            RoomPurposeAndSabineControls(
                room = room,
                isPro = isPro,
                onUpdateRoom = onUpdateRoom,
                onOpenPaywall = onOpenPaywall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomPurposeAndSabineControls(
    room: RoomDimensions,
    isPro: Boolean,
    onUpdateRoom: (Float?, Float?, Float?, RoomPurpose?, Float?) -> Unit,
    onOpenPaywall: () -> Unit,
) {
    Text(
        text = stringResource(R.string.label_room_purpose),
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = 4.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        RoomPurpose.entries.forEach { purpose ->
            FilterChip(
                selected = room.purpose == purpose,
                onClick = { onUpdateRoom(null, null, null, purpose, null) },
                label = { Text(stringResource(purpose.labelRes())) },
            )
        }
    }

    if (isPro) {
        Text(
            text = stringResource(R.string.label_sabine_presets, fmt2(room.sabineAbsorptionAlpha)),
            style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                R.string.preset_drywall to 0.12f,
                R.string.preset_studio_treated to 0.28f,
                R.string.preset_vocal_booth to 0.52f,
            ).forEach { (labelRes, alpha) ->
                FilterChip(
                    selected = kotlin.math.abs(room.sabineAbsorptionAlpha - alpha) < 0.03f,
                    onClick = { onUpdateRoom(null, null, null, null, alpha) },
                    label = { Text(stringResource(labelRes)) },
                )
            }
        }
    } else {
        TextButton(onClick = onOpenPaywall) {
            Text(stringResource(R.string.action_unlock_sabine_pro))
        }
    }
}

@Composable
private fun DimensionSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tag: String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MonoTabularStyle, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.testTag(tag),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FirstReflectionStrikesCard(
    strikes: List<ReflectionStrike>,
    metric: Boolean,
) {
    val priorityStrikes = strikes.filter { it.isDangerousEarlyReflection }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.testTag("card_first_reflections"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.label_first_reflections), style = MaterialTheme.typography.titleMedium)
            if (priorityStrikes.isEmpty()) {
                Text(
                    text = stringResource(R.string.raytrace_no_early_strikes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            } else {
                priorityStrikes.forEach { strike ->
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${strike.sourceLabel} → ${strike.wallLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(
                            text = "(${formatDim(strike.strikeXFt, metric)}, ${formatDim(strike.strikeYFt, metric)}) " +
                                "• +${fmt1(strike.delayMs)} ms",
                            style = MonoTabularStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandingWaveModesCard(
    modes: List<RoomMode>,
    modalGrade: String,
) {
    val axial = modes.filter { it.modeType == ModeType.AXIAL }.take(10)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.testTag("card_standing_modes"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_modes_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.label_modal_grade, modalGrade),
                    style = MonoTabularStyle,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                axial.forEach { mode ->
                    AssistChip(
                        onClick = {},
                        label = {
                            val flag = if (mode.isClusteredWarning) " !" else ""
                            Text(
                                text = "${mode.orderLabel} ${fmt1(mode.frequencyHz)}Hz$flag",
                                style = MonoTabularStyle,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiRoomComparisonCard(
    state: EchoRoomUiState,
    onOpenPaywall: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.label_multi_room_matrix), style = MaterialTheme.typography.titleMedium)
            if (!state.entitlement.isProActive) {
                Text(
                    text = stringResource(R.string.multi_room_pro_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onOpenPaywall, modifier = Modifier.testTag("btn_unlock_matrix_pro")) {
                    Text(stringResource(R.string.action_unlock_matrix_pro))
                }
            } else {
                state.savedRooms.forEach { (room, _) ->
                    val latest = state.measurements.firstOrNull { it.roomId == room.id }
                    val rtText =
                        latest?.let { stringResource(R.string.label_rt60_measured, fmt2(it.averageRt60Seconds)) }
                            ?: stringResource(
                                R.string.label_rt60_sabine,
                                fmt2(AcousticDspEngine.calculateSabineRt60(room)),
                            )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(room.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(rtText, style = MonoTabularStyle, color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

private fun formatDim(
    feet: Float,
    metric: Boolean,
): String =
    if (metric) {
        String.format(Locale.US, "%.2fm", feet * 0.3048f)
    } else {
        String.format(Locale.US, "%.1fft", feet)
    }

private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
