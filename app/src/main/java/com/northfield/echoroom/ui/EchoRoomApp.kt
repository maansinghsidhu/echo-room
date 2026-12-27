package com.northfield.echoroom.ui

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.ui.screens.ImpulseDecayScreen
import com.northfield.echoroom.ui.screens.ProPaywallSheet
import com.northfield.echoroom.ui.screens.RoomRayTraceScreen
import com.northfield.echoroom.ui.screens.StudioSettingsScreen
import com.northfield.echoroom.ui.screens.TreatmentAdvisorScreen
import com.northfield.echoroom.ui.theme.EchoRoomTheme

enum class EchoRoomTab(
    val label: String,
    val icon: ImageVector,
    val tag: String,
) {
    DECAY("Decay", Icons.Outlined.GraphicEq, "nav_decay"),
    RAYTRACE("Ray-Trace", Icons.Outlined.GridOn, "nav_raytrace"),
    TREATMENT("AI Plan", Icons.Outlined.AutoAwesome, "nav_treatment"),
    STUDIO("Studio", Icons.Outlined.Tune, "nav_studio"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun EchoRoomApp(
    state: EchoRoomUiState,
    selectedPhotos: List<Bitmap>,
    activity: Activity?,
    initialTab: EchoRoomTab = EchoRoomTab.DECAY,
    onRequestMicAndCaptureClap: () -> Unit,
    onRequestMicAndCaptureSweep: () -> Unit,
    onRunDemoImpulse: () -> Unit,
    onSelectBand: (Int) -> Unit,
    onImportCalibration: () -> Unit,
    onClearCalibration: () -> Unit,
    onShareSweepWav: () -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    onShareTextSummary: () -> Unit,
    onDeleteMeasurement: (String) -> Unit,
    onUpdateRoom: (
        Float?,
        Float?,
        Float?,
        com.northfield.echoroom.domain.RoomPurpose?,
        Float?,
    ) -> Unit,
    onGeometryChange: (com.northfield.echoroom.domain.SpeakerListenerGeometry) -> Unit,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onSelectRoom: (String) -> Unit,
    onCreateRoom: (String, Float, Float, Float, com.northfield.echoroom.domain.RoomPurpose) -> Unit,
    onSetUnprocessed: (Boolean) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPreviewPro: (Boolean) -> Unit,
    onPurchasePro: (Activity, ProPlanTier) -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: (Activity) -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    var activeTab by rememberSaveable { mutableStateOf(initialTab) }
    var showPaywall by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onDismissBanner()
        }
    }

    EchoRoomTheme(dynamicColor = state.preferences.useDynamicColor) {
        Scaffold(
            modifier =
                Modifier
                    .fillMaxSize()
                    .semantics { testTagsAsResourceId = true },
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "EchoRoom",
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = state.activeRoom.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        DualViewSwitcher(
                            activeTab = activeTab,
                            onSelect = { activeTab = it },
                        )
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    EchoRoomTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.tag),
                        )
                    }
                }
            },
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when (activeTab) {
                EchoRoomTab.DECAY ->
                    ImpulseDecayScreen(
                        state = state,
                        onCaptureClap = onRequestMicAndCaptureClap,
                        onCaptureSweep = onRequestMicAndCaptureSweep,
                        onRunDemoImpulse = onRunDemoImpulse,
                        onSelectBand = onSelectBand,
                        onImportCalibration = onImportCalibration,
                        onShareSweepWav = onShareSweepWav,
                        onExportCsv = onExportCsv,
                        onDeleteMeasurement = onDeleteMeasurement,
                        modifier = contentModifier,
                    )
                EchoRoomTab.RAYTRACE ->
                    RoomRayTraceScreen(
                        state = state,
                        onUpdateRoom = onUpdateRoom,
                        onGeometryChange = onGeometryChange,
                        onOpenPaywall = { showPaywall = true },
                        modifier = contentModifier,
                    )
                EchoRoomTab.TREATMENT ->
                    TreatmentAdvisorScreen(
                        state = state,
                        selectedPhotos = selectedPhotos,
                        onPickPhotos = onPickPhotos,
                        onGeneratePlan = onGeneratePlan,
                        onExportPdf = onExportPdf,
                        onShareTextSummary = onShareTextSummary,
                        onOpenPaywall = { showPaywall = true },
                        modifier = contentModifier,
                    )
                EchoRoomTab.STUDIO ->
                    StudioSettingsScreen(
                        state = state,
                        onSelectRoom = onSelectRoom,
                        onCreateRoom = onCreateRoom,
                        onSetUnprocessed = onSetUnprocessed,
                        onSetMetricUnits = onSetMetricUnits,
                        onSetDynamicColor = onSetDynamicColor,
                        onSetPreviewPro = onSetPreviewPro,
                        onClearMicCalibration = onClearCalibration,
                        onOpenPaywall = { showPaywall = true },
                        onRestorePurchases = onRestorePurchases,
                        onGoogleSignIn = {
                            if (activity != null) onGoogleSignIn(activity)
                        },
                        onSignOut = onSignOut,
                        onCloudSync = onCloudSync,
                        modifier = contentModifier,
                    )
            }

            if (showPaywall) {
                ProPaywallSheet(
                    entitlement = state.entitlement,
                    onSelectPlan = { tier ->
                        if (activity != null) {
                            onPurchasePro(activity, tier)
                        }
                    },
                    onRestorePurchases = onRestorePurchases,
                    onEnablePreviewPro = { onSetPreviewPro(true) },
                    onDismiss = { showPaywall = false },
                )
            }
        }
    }
}

@Composable
private fun DualViewSwitcher(
    activeTab: EchoRoomTab,
    onSelect: (EchoRoomTab) -> Unit,
) {
    val dualTabs = listOf(EchoRoomTab.DECAY, EchoRoomTab.RAYTRACE)
    Row(modifier = Modifier.padding(end = 8.dp)) {
        SingleChoiceSegmentedButtonRow {
            dualTabs.forEachIndexed { idx, tab ->
                SegmentedButton(
                    selected = activeTab == tab,
                    onClick = { onSelect(tab) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = dualTabs.size),
                    modifier = Modifier.testTag("dual_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
