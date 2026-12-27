package com.northfield.echoroom.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.R
import com.northfield.echoroom.domain.ImpulseMeasurement
import com.northfield.echoroom.domain.OctaveBand
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.components.OctaveTargetBandChart
import com.northfield.echoroom.ui.components.SchroederDecayCurveCanvas
import com.northfield.echoroom.ui.labelRes
import com.northfield.echoroom.ui.theme.MonoTabularStyle
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ImpulseDecayScreen(
    state: EchoRoomUiState,
    onCaptureClap: () -> Unit,
    onCaptureSweep: () -> Unit,
    onRunDemoImpulse: () -> Unit,
    onSelectBand: (Int) -> Unit,
    onImportCalibration: () -> Unit,
    onShareSweepWav: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDelete = pendingDeleteId?.let { id -> state.measurements.firstOrNull { it.id == id } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            CaptureStudioHeroCard(
                state = state,
                onCaptureClap = onCaptureClap,
                onCaptureSweep = onCaptureSweep,
                onRunDemoImpulse = onRunDemoImpulse,
            )
        }

        item {
            NativeAudioUtilitiesRow(
                micProfileName = state.preferences.micCalibration?.name,
                hasMeasurement = state.activeMeasurement != null,
                onImportCalibration = onImportCalibration,
                onShareSweepWav = onShareSweepWav,
                onExportCsv = onExportCsv,
            )
        }

        item {
            val active = state.activeMeasurement
            if (active == null) {
                EmptyImpulseCard(onRunDemoImpulse = onRunDemoImpulse)
            } else {
                OctaveAndSchroederCard(
                    measurement = active,
                    selectedBandIndex = state.selectedBandIndex,
                    targetMinRt60 = state.activeRoom.purpose.targetMinRt60,
                    targetMaxRt60 = state.activeRoom.purpose.targetMaxRt60,
                    onSelectBand = onSelectBand,
                )
            }
        }

        if (state.measurements.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.label_history_title, state.measurements.size),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(state.measurements, key = { it.id }) { measurement ->
                MeasurementHistoryRow(
                    measurement = measurement,
                    onDeleteClick = { pendingDeleteId = measurement.id },
                )
            }
        }
    }

    pendingDelete?.let { target ->
        DeleteMeasurementDialog(
            target = target,
            onConfirm = {
                onDeleteMeasurement(target.id)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
}

@Composable
private fun DeleteMeasurementDialog(
    target: ImpulseMeasurement,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_delete_measurement_title)) },
        text = {
            Text(
                stringResource(
                    R.string.dialog_delete_measurement_body,
                    target.sourceLabel,
                    fmt2(target.averageRt60Seconds),
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptureStudioHeroCard(
    state: EchoRoomUiState,
    onCaptureClap: () -> Unit,
    onCaptureSweep: () -> Unit,
    onRunDemoImpulse: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeRoom.name,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text =
                            stringResource(
                                R.string.impulse_target_range,
                                stringResource(state.activeRoom.purpose.labelRes()),
                                fmt2(state.activeRoom.purpose.targetMinRt60),
                                fmt2(state.activeRoom.purpose.targetMaxRt60),
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            text =
                                if (state.preferences.preferUnprocessedAudio && state.supportsUnprocessedAudio) {
                                    stringResource(R.string.chip_unprocessed_source)
                                } else {
                                    stringResource(R.string.chip_raw_mic_source)
                                },
                            style = MonoTabularStyle,
                        )
                    },
                )
            }

            if (state.isCapturing) {
                val meterNorm = ((state.liveDbfs + 60f) / 60f).coerceIn(0.05f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text =
                            stringResource(
                                R.string.capture_status_dbfs,
                                state.captureStatusText,
                                fmt1(state.liveDbfs),
                            ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LinearProgressIndicator(
                        progress = { meterNorm },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                    )
                }
            }

            CaptureActionButtonsRow(
                isCapturing = state.isCapturing,
                onCaptureClap = onCaptureClap,
                onCaptureSweep = onCaptureSweep,
                onRunDemoImpulse = onRunDemoImpulse,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptureActionButtonsRow(
    isCapturing: Boolean,
    onCaptureClap: () -> Unit,
    onCaptureSweep: () -> Unit,
    onRunDemoImpulse: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(
            onClick = onCaptureClap,
            enabled = !isCapturing,
            modifier = Modifier.testTag("btn_capture_clap"),
        ) {
            Icon(Icons.Outlined.Mic, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_capture_clap))
        }

        OutlinedButton(
            onClick = onCaptureSweep,
            enabled = !isCapturing,
            modifier = Modifier.testTag("btn_capture_sweep"),
        ) {
            Icon(Icons.Outlined.GraphicEq, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.action_capture_sweep))
        }

        OutlinedButton(
            onClick = onRunDemoImpulse,
            enabled = !isCapturing,
            modifier = Modifier.testTag("btn_demo_impulse"),
        ) {
            Text(stringResource(R.string.action_demo_impulse))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NativeAudioUtilitiesRow(
    micProfileName: String?,
    hasMeasurement: Boolean,
    onImportCalibration: () -> Unit,
    onShareSweepWav: () -> Unit,
    onExportCsv: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AssistChip(
            onClick = onImportCalibration,
            modifier = Modifier.testTag("btn_import_cal"),
            leadingIcon = {
                Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.cd_import_cal))
            },
            label = { Text(micProfileName ?: stringResource(R.string.action_import_cal)) },
        )
        AssistChip(
            onClick = onShareSweepWav,
            modifier = Modifier.testTag("btn_share_sweep_wav"),
            leadingIcon = {
                Icon(Icons.Outlined.AudioFile, contentDescription = stringResource(R.string.cd_share_sweep_wav))
            },
            label = { Text(stringResource(R.string.action_share_sweep_wav)) },
        )
        if (hasMeasurement) {
            AssistChip(
                onClick = onExportCsv,
                modifier = Modifier.testTag("btn_export_csv"),
                leadingIcon = {
                    Icon(Icons.Outlined.Share, contentDescription = stringResource(R.string.cd_export_csv))
                },
                label = { Text(stringResource(R.string.action_export_csv)) },
            )
        }
    }
}

@Composable
private fun EmptyImpulseCard(onRunDemoImpulse: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.label_empty_impulse),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.empty_impulse_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRunDemoImpulse, modifier = Modifier.testTag("btn_empty_demo_impulse")) {
                Text(stringResource(R.string.action_run_demo_impulse))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OctaveAndSchroederCard(
    measurement: ImpulseMeasurement,
    selectedBandIndex: Int,
    targetMinRt60: Float,
    targetMaxRt60: Float,
    onSelectBand: (Int) -> Unit,
) {
    val selectedBand = measurement.bandMetrics.getOrNull(selectedBandIndex) ?: measurement.bandMetrics.firstOrNull()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.testTag("card_rt60_analysis"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = stringResource(R.string.label_spectrum_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${measurement.sourceLabel} • ${measurement.micProfileName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(R.string.label_avg_rt60, fmt2(measurement.averageRt60Seconds)),
                    style = MonoTabularStyle.copy(color = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("txt_avg_rt60"),
                )
            }

            OctaveTargetBandChart(
                bandMetrics = measurement.bandMetrics,
                selectedIndex = selectedBandIndex,
                targetMinRt60 = targetMinRt60,
                targetMaxRt60 = targetMaxRt60,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OctaveBand.entries.forEachIndexed { idx, band ->
                    FilterChip(
                        selected = idx == selectedBandIndex,
                        onClick = { onSelectBand(idx) },
                        label = { Text("${band.label}Hz", style = MonoTabularStyle) },
                    )
                }
            }

            if (selectedBand != null) {
                Text(
                    text = stringResource(R.string.label_schroeder_curve, selectedBand.band.centerHz),
                    style = MaterialTheme.typography.labelLarge,
                )
                SchroederDecayCurveCanvas(curveDb = selectedBand.schroederCurveDb)

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricPill("RT60", "${fmt2(selectedBand.rt60Seconds)}s")
                    MetricPill("EDT", "${fmt2(selectedBand.edtSeconds)}s")
                    MetricPill("T20", "${fmt2(selectedBand.t20Seconds)}s")
                    MetricPill("T30", "${fmt2(selectedBand.t30Seconds)}s")
                    MetricPill("SNR", "${fmt1(selectedBand.snrDb)} dB")
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoTabularStyle,
        )
    }
}

@Composable
private fun MeasurementHistoryRow(
    measurement: ImpulseMeasurement,
    onDeleteClick: () -> Unit,
) {
    val dateLabel =
        remember(measurement.timestampEpochMs) {
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(Date(measurement.timestampEpochMs))
        }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${measurement.sourceLabel} • ${measurement.roomName}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        stringResource(
                            R.string.label_history_meta,
                            dateLabel,
                            fmt2(measurement.averageRt60Seconds),
                            measurement.modalGrade,
                        ),
                    style = MonoTabularStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_measurement),
                )
            }
        }
    }
}

private fun fmt1(v: Float): String = String.format(Locale.US, "%.1f", v)

private fun fmt2(v: Float): String = String.format(Locale.US, "%.2f", v)
