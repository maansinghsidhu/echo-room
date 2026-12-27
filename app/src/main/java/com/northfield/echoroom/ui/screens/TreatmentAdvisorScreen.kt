package com.northfield.echoroom.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.R
import com.northfield.echoroom.domain.TreatmentPlacement
import com.northfield.echoroom.domain.TreatmentPlan
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.theme.MonoTabularStyle
import java.util.Locale

private const val AI_MODEL_BADGE = "gemini-2.5-flash"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TreatmentAdvisorScreen(
    state: EchoRoomUiState,
    selectedPhotos: List<Bitmap>,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onExportPdf: () -> Unit,
    onShareTextSummary: () -> Unit,
    onOpenPaywall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePlan = state.treatmentPlans.firstOrNull { it.roomId == state.activeRoom.id }
        ?: state.treatmentPlans.firstOrNull()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("list_treatment"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            AiPlannerCard(
                state = state,
                selectedPhotos = selectedPhotos,
                onPickPhotos = onPickPhotos,
                onGeneratePlan = onGeneratePlan,
                onOpenPaywall = onOpenPaywall,
            )
        }

        item {
            ReportsExportCard(
                isPro = state.entitlement.isProActive,
                onExportPdf = onExportPdf,
                onShareTextSummary = onShareTextSummary,
                onOpenPaywall = onOpenPaywall,
            )
        }

        if (activePlan == null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.treatment_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.treatment_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            item {
                TreatmentPlanSummaryCard(plan = activePlan)
            }
            items(activePlan.placements, key = { it.id }) { placement ->
                TreatmentPlacementCard(placement = placement)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPlannerCard(
    state: EchoRoomUiState,
    selectedPhotos: List<Bitmap>,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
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
                Text(
                    text = stringResource(R.string.label_ai_planner),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                AssistChip(onClick = {}, label = { Text(AI_MODEL_BADGE, style = MonoTabularStyle) })
            }
            Text(
                text = stringResource(R.string.ai_planner_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (selectedPhotos.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedPhotos.forEach { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_selected_room_photo),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
            }

            AiPlannerActionsRow(
                photoCount = selectedPhotos.size,
                isProActive = state.entitlement.isProActive,
                isGeneratingPlan = state.isGeneratingPlan,
                onPickPhotos = onPickPhotos,
                onGeneratePlan = onGeneratePlan,
                onOpenPaywall = onOpenPaywall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPlannerActionsRow(
    photoCount: Int,
    isProActive: Boolean,
    isGeneratingPlan: Boolean,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = onPickPhotos,
            modifier = Modifier.testTag("btn_pick_room_photos"),
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(
                if (photoCount == 0) {
                    stringResource(R.string.action_add_room_photos)
                } else {
                    stringResource(R.string.label_photos_count, photoCount)
                },
            )
        }

        if (isProActive) {
            Button(
                onClick = onGeneratePlan,
                enabled = !isGeneratingPlan,
                modifier = Modifier.testTag("btn_generate_ai_plan"),
            ) {
                if (isGeneratingPlan) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.label_analyzing_room))
                } else {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_generate_plan))
                }
            }
        } else {
            Button(
                onClick = onOpenPaywall,
                modifier = Modifier.testTag("btn_unlock_ai_pro"),
            ) {
                Text(stringResource(R.string.action_unlock_ai_pro))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReportsExportCard(
    isPro: Boolean,
    onExportPdf: () -> Unit,
    onShareTextSummary: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.label_reports_deliverables), style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onShareTextSummary,
                    modifier = Modifier.testTag("btn_share_text_summary"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_share_brief))
                }

                if (isPro) {
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("btn_export_pdf"),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_export_pdf))
                    }
                } else {
                    OutlinedButton(onClick = onOpenPaywall) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pdf_pro))
                    }
                }
            }
        }
    }
}

@Composable
private fun TreatmentPlanSummaryCard(plan: TreatmentPlan) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.testTag("card_treatment_summary"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "${plan.roomName} • ${plan.providerLabel}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = plan.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun TreatmentPlacementCard(placement: TreatmentPlacement) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "#${placement.priority} ${placement.title}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = String.format(Locale.US, "%.2fs", placement.expectedRt60DeltaSeconds),
                    style = MonoTabularStyle,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                text = "${placement.wallOrCorner} • ${placement.targetBands}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text =
                    stringResource(
                        R.string.label_placement_position,
                        placement.coordinatesText,
                        placement.dimensionsText,
                    ),
                style = MonoTabularStyle,
            )
            Text(
                text = stringResource(R.string.label_placement_diy, placement.diyOption),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.label_placement_commercial, placement.commercialOption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
