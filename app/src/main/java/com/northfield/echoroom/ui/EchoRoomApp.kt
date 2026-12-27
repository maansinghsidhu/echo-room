package com.northfield.echoroom.ui

import android.app.Activity
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.R
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.domain.SpeakerListenerGeometry
import com.northfield.echoroom.ui.screens.ImpulseDecayScreen
import com.northfield.echoroom.ui.screens.ProPaywallSheet
import com.northfield.echoroom.ui.screens.RoomRayTraceScreen
import com.northfield.echoroom.ui.screens.StudioSettingsScreen
import com.northfield.echoroom.ui.screens.TreatmentAdvisorScreen
import com.northfield.echoroom.ui.theme.EchoRoomTheme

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
    onUpdateRoom: (Float?, Float?, Float?, RoomPurpose?, Float?) -> Unit,
    onGeometryChange: (SpeakerListenerGeometry) -> Unit,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onSelectRoom: (String) -> Unit,
    onCreateRoom: (String, Float, Float, Float, RoomPurpose) -> Unit,
    onSetUnprocessed: (Boolean) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPreviewPro: (Boolean) -> Unit,
    onPurchasePro: (Activity, ProPlanTier) -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: (Activity) -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onDismissBanner: () -> Unit,
) {
    var activeTab by rememberSaveable { mutableStateOf(initialTab) }
    var showPaywall by rememberSaveable { mutableStateOf(false) }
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
            modifier = Modifier.fillMaxSize().semantics { testTagsAsResourceId = true },
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = { EchoRoomTopBar(state.activeRoom.name, activeTab) { activeTab = it } },
            bottomBar = { EchoRoomBottomBar(activeTab) { activeTab = it } },
        ) { innerPadding ->
            EchoRoomTabBody(
                activeTab = activeTab,
                state = state,
                selectedPhotos = selectedPhotos,
                activity = activity,
                modifier = Modifier.padding(innerPadding),
                onRequestMicAndCaptureClap = onRequestMicAndCaptureClap,
                onRequestMicAndCaptureSweep = onRequestMicAndCaptureSweep,
                onRunDemoImpulse = onRunDemoImpulse,
                onSelectBand = onSelectBand,
                onImportCalibration = onImportCalibration,
                onClearCalibration = onClearCalibration,
                onShareSweepWav = onShareSweepWav,
                onExportCsv = onExportCsv,
                onExportPdf = onExportPdf,
                onShareTextSummary = onShareTextSummary,
                onDeleteMeasurement = onDeleteMeasurement,
                onUpdateRoom = onUpdateRoom,
                onGeometryChange = onGeometryChange,
                onPickPhotos = onPickPhotos,
                onGeneratePlan = onGeneratePlan,
                onSelectRoom = onSelectRoom,
                onCreateRoom = onCreateRoom,
                onSetUnprocessed = onSetUnprocessed,
                onSetMetricUnits = onSetMetricUnits,
                onSetDynamicColor = onSetDynamicColor,
                onSetPreviewPro = onSetPreviewPro,
                onRestorePurchases = onRestorePurchases,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = onSignOut,
                onCloudSync = onCloudSync,
                onDeleteCloudData = onDeleteCloudData,
                onOpenPaywall = { showPaywall = true },
            )

            if (showPaywall) {
                ProPaywallSheet(
                    entitlement = state.entitlement,
                    onSelectPlan = { tier -> if (activity != null) onPurchasePro(activity, tier) },
                    onRestorePurchases = onRestorePurchases,
                    onEnablePreviewPro = { onSetPreviewPro(true) },
                    onDismiss = { showPaywall = false },
                )
            }
        }
    }
}

@Composable
private fun EchoRoomTabBody(
    activeTab: EchoRoomTab,
    state: EchoRoomUiState,
    selectedPhotos: List<Bitmap>,
    activity: Activity?,
    modifier: Modifier,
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
    onUpdateRoom: (Float?, Float?, Float?, RoomPurpose?, Float?) -> Unit,
    onGeometryChange: (SpeakerListenerGeometry) -> Unit,
    onPickPhotos: () -> Unit,
    onGeneratePlan: () -> Unit,
    onSelectRoom: (String) -> Unit,
    onCreateRoom: (String, Float, Float, Float, RoomPurpose) -> Unit,
    onSetUnprocessed: (Boolean) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPreviewPro: (Boolean) -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: (Activity) -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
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
                modifier = modifier,
            )
        EchoRoomTab.RAYTRACE ->
            RoomRayTraceScreen(
                state = state,
                onUpdateRoom = onUpdateRoom,
                onGeometryChange = onGeometryChange,
                onOpenPaywall = onOpenPaywall,
                modifier = modifier,
            )
        EchoRoomTab.TREATMENT ->
            TreatmentAdvisorScreen(
                state = state,
                selectedPhotos = selectedPhotos,
                onPickPhotos = onPickPhotos,
                onGeneratePlan = onGeneratePlan,
                onExportPdf = onExportPdf,
                onShareTextSummary = onShareTextSummary,
                onOpenPaywall = onOpenPaywall,
                modifier = modifier,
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
                onOpenPaywall = onOpenPaywall,
                onRestorePurchases = onRestorePurchases,
                onGoogleSignIn = { if (activity != null) onGoogleSignIn(activity) },
                onSignOut = onSignOut,
                onCloudSync = onCloudSync,
                onDeleteCloudData = onDeleteCloudData,
                modifier = modifier,
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EchoRoomTopBar(
    roomName: String,
    activeTab: EchoRoomTab,
    onSelect: (EchoRoomTab) -> Unit,
) {
    val compactTopBar = LocalConfiguration.current.fontScale <= 1.25f
    TopAppBar(
        title = {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = roomName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            if (compactTopBar) {
                DualViewSwitcher(activeTab = activeTab, onSelect = onSelect)
            }
        },
    )
}

@Composable
private fun EchoRoomBottomBar(
    activeTab: EchoRoomTab,
    onSelect: (EchoRoomTab) -> Unit,
) {
    NavigationBar {
        EchoRoomTab.entries.forEach { tab ->
            val tabLabel = stringResource(tab.labelRes)
            NavigationBarItem(
                selected = activeTab == tab,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = tabLabel) },
                label = {
                    Text(
                        text = tabLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.testTag(tab.tag),
            )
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
                        text = stringResource(tab.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
