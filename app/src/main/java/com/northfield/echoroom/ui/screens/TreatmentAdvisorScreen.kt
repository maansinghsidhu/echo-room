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
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.domain.TreatmentPlacement
import com.northfield.echoroom.domain.TreatmentPlan
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.theme.MonoTabularStyle
import java.util.Locale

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
                        Text("No Acoustic Treatment Blueprint Yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Attach optional wall/corner photos and run the Gemini 2.5 Flash Acoustic " +
                                "Planner to get exact inch coordinates for bass traps and first-reflection panels.",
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
                    text = "AI Room-Photo Acoustic Planner",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                AssistChip(onClick = {}, label = { Text("gemini-2.5-flash", style = MonoTabularStyle) })
            }
            Text(
                text = "Combines wall/corner photos with your 63 Hz–8 kHz RT60 data and mirror-image " +
                    "coordinates to output DIY mineral-wool & commercial panel placements.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (selectedPhotos.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    selectedPhotos.forEach { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected room photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
            }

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
                    Text(if (selectedPhotos.isEmpty()) "Add Room Photos" else "Photos (${selectedPhotos.size})")
                }

                if (state.entitlement.isProActive) {
                    Button(
                        onClick = onGeneratePlan,
                        enabled = !state.isGeneratingPlan,
                        modifier = Modifier.testTag("btn_generate_ai_plan"),
                    ) {
                        if (state.isGeneratingPlan) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing Room...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Generate Panel Plan")
                        }
                    }
                } else {
                    Button(
                        onClick = onOpenPaywall,
                        modifier = Modifier.testTag("btn_unlock_ai_pro"),
                    ) {
                        Text("Unlock AI Planner (Pro)")
                    }
                }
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
            Text("Studio Reports & Deliverables", style = MaterialTheme.typography.titleMedium)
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
                    Text("Share Mode Brief (Free)")
                }

                if (isPro) {
                    Button(
                        onClick = onExportPdf,
                        modifier = Modifier.testTag("btn_export_pdf"),
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export Branded PDF")
                    }
                } else {
                    OutlinedButton(onClick = onOpenPaywall) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Branded PDF Report (Pro)")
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
                text = "Position: ${placement.coordinatesText} (${placement.dimensionsText})",
                style = MonoTabularStyle,
            )
            Text(
                text = "DIY: ${placement.diyOption}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Commercial: ${placement.commercialOption}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
