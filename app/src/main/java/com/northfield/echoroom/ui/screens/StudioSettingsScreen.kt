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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.BuildConfig
import com.northfield.echoroom.billing.EntitlementState
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.billing.ProProductUi
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.theme.MonoTabularStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudioSettingsScreen(
    state: EchoRoomUiState,
    onSelectRoom: (String) -> Unit,
    onCreateRoom: (String, Float, Float, Float, RoomPurpose) -> Unit,
    onSetUnprocessed: (Boolean) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetPreviewPro: (Boolean) -> Unit,
    onClearMicCalibration: () -> Unit,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onDeleteCloudData: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateRoomDialog by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("list_studio"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            RoomProfilesCard(
                state = state,
                onSelectRoom = onSelectRoom,
                onShowCreateDialog = { showCreateRoomDialog = true },
            )
        }

        item {
            ProMembershipCard(
                entitlement = state.entitlement,
                onOpenPaywall = onOpenPaywall,
                onRestorePurchases = onRestorePurchases,
                onSetPreviewPro = onSetPreviewPro,
            )
        }

        item {
            AudioAndAppearanceCard(
                state = state,
                onSetUnprocessed = onSetUnprocessed,
                onSetMetricUnits = onSetMetricUnits,
                onSetDynamicColor = onSetDynamicColor,
                onClearMicCalibration = onClearMicCalibration,
            )
        }

        item {
            CloudSyncCard(
                state = state,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = onSignOut,
                onCloudSync = onCloudSync,
                onDeleteCloudData = onDeleteCloudData,
                onOpenPaywall = onOpenPaywall,
            )
        }
    }

    if (showCreateRoomDialog) {
        CreateRoomDialog(
            onDismiss = { showCreateRoomDialog = false },
            onConfirm = { name, l, w, h, purpose ->
                onCreateRoom(name, l, w, h, purpose)
                showCreateRoomDialog = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomProfilesCard(
    state: EchoRoomUiState,
    onSelectRoom: (String) -> Unit,
    onShowCreateDialog: () -> Unit,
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
                    text = "Studio Room Profiles",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                OutlinedButton(
                    onClick = onShowCreateDialog,
                    modifier = Modifier.testTag("btn_new_room"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("New Room")
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                state.savedRooms.forEach { (room, _) ->
                    FilterChip(
                        selected = room.id == state.activeRoom.id,
                        onClick = { onSelectRoom(room.id) },
                        label = { Text(room.name) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProMembershipCard(
    entitlement: EntitlementState,
    onOpenPaywall: () -> Unit,
    onRestorePurchases: () -> Unit,
    onSetPreviewPro: (Boolean) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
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
                        text = entitlement.activePlanLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = "Unlock Gemini 2.5 Flash room-photo plans, branded PDFs, multi-room matrix & sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.WorkspacePremium,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            entitlement.statusMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpenPaywall,
                    modifier = Modifier.testTag("btn_open_pro_paywall"),
                ) {
                    Text(if (entitlement.isPaidPro) "Manage Pro Plans" else "Upgrade to EchoRoom Pro")
                }
                OutlinedButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier.testTag("btn_restore_purchases"),
                ) {
                    Text("Restore Purchases")
                }
            }

            if (BuildConfig.DEBUG || !BuildConfig.BILLING_ENABLED) {
                TestProPreviewToggleRow(
                    isPreviewPro = entitlement.isPreviewPro,
                    onSetPreviewPro = onSetPreviewPro,
                )
            }
        }
    }
}

@Composable
private fun TestProPreviewToggleRow(
    isPreviewPro: Boolean,
    onSetPreviewPro: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Test Pro Preview (Offline QA)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = "Evaluate Pro screens & workflows offline without Play billing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Switch(
            checked = isPreviewPro,
            onCheckedChange = onSetPreviewPro,
            modifier = Modifier.testTag("switch_test_pro_preview"),
        )
    }
}

@Composable
private fun AudioAndAppearanceCard(
    state: EchoRoomUiState,
    onSetUnprocessed: (Boolean) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onClearMicCalibration: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Audio DSP & Preferences", style = MaterialTheme.typography.titleMedium)

            SettingSwitchRow(
                title = "Prefer UNPROCESSED Raw Mic Source",
                subtitle =
                    if (state.supportsUnprocessedAudio) {
                        "Hardware supports raw AGC-bypassed capture (<125 Hz accurate)."
                    } else {
                        "Device falls back to VOICE_RECOGNITION / MIC cleanly."
                    },
                checked = state.preferences.preferUnprocessedAudio,
                onCheckedChange = onSetUnprocessed,
                tag = "switch_unprocessed_audio",
            )

            SettingSwitchRow(
                title = "Metric Units (Meters)",
                subtitle = "Display room geometry & wall strike offsets in meters.",
                checked = state.preferences.useMetricUnits,
                onCheckedChange = onSetMetricUnits,
                tag = "switch_metric_units",
            )

            SettingSwitchRow(
                title = "Material You Dynamic Color",
                subtitle = "Use wallpaper palette instead of Nordic Birch & Felt Blueprint.",
                checked = state.preferences.useDynamicColor,
                onCheckedChange = onSetDynamicColor,
                tag = "switch_dynamic_color",
            )

            state.preferences.micCalibration?.let { curve ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cal File: ${curve.name} (${curve.points.size} pts)",
                        style = MonoTabularStyle,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearMicCalibration) {
                        Text("Clear")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudSyncCard(
    state: EchoRoomUiState,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onDeleteCloudData: () -> Unit,
    onOpenPaywall: () -> Unit,
) {
    var confirmDeleteCloud by rememberSaveable { mutableStateOf(false) }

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
                    text = "EchoRoom Cloud Sync (Optional)",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Outlined.CloudSync, contentDescription = null)
            }
            Text(
                text = state.cloudAccount.statusMessage ?: "All acoustic data is saved locally offline first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CloudSyncActionsRow(
                state = state,
                onGoogleSignIn = onGoogleSignIn,
                onSignOut = onSignOut,
                onCloudSync = onCloudSync,
                onOpenPaywall = onOpenPaywall,
                onRequestDeleteCloud = { confirmDeleteCloud = true },
            )
        }
    }

    if (confirmDeleteCloud) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCloud = false },
            title = { Text("Delete Cloud Data?") },
            text = {
                Text(
                    "Permanently delete your synced cloud rooms, RT60 sweeps, AI history, " +
                        "and sign out? Local device data remains untouched.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteCloud = false
                        onDeleteCloudData()
                    },
                ) {
                    Text("Delete Cloud Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCloud = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CloudSyncActionsRow(
    state: EchoRoomUiState,
    onGoogleSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onCloudSync: () -> Unit,
    onOpenPaywall: () -> Unit,
    onRequestDeleteCloud: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (!state.cloudAccount.isSignedIn) {
            OutlinedButton(
                onClick = onGoogleSignIn,
                enabled = state.cloudAccount.isFirebaseConfigured,
                modifier = Modifier.testTag("btn_google_signin"),
            ) {
                Text("Sign In with Google")
            }
        } else {
            OutlinedButton(onClick = onSignOut) {
                Text("Sign Out")
            }
            OutlinedButton(
                onClick = onRequestDeleteCloud,
                enabled = !state.cloudAccount.isSyncing,
                modifier = Modifier.testTag("btn_delete_cloud_data"),
            ) {
                Text("Delete Cloud Data & Sign Out")
            }
        }

        if (state.entitlement.isProActive) {
            Button(
                onClick = onCloudSync,
                enabled = !state.cloudAccount.isSyncing,
                modifier = Modifier.testTag("btn_cloud_sync"),
            ) {
                Text(if (state.cloudAccount.isSyncing) "Syncing..." else "Sync Workspace")
            }
        } else {
            OutlinedButton(onClick = onOpenPaywall) {
                Text("Cloud Sync (Pro)")
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun CreateRoomDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Float, Float, Float, RoomPurpose) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("Vocal Booth B") }
    var lengthText by rememberSaveable { mutableStateOf("12.0") }
    var widthText by rememberSaveable { mutableStateOf("10.0") }
    var heightText by rememberSaveable { mutableStateOf("8.5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Studio Room") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Room Name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = lengthText,
                    onValueChange = { lengthText = it },
                    label = { Text("Length (ft)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { widthText = it },
                    label = { Text("Width (ft)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text("Ceiling Height (ft)") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        name,
                        lengthText.toFloatOrNull() ?: 12f,
                        widthText.toFloatOrNull() ?: 10f,
                        heightText.toFloatOrNull() ?: 8.5f,
                        RoomPurpose.CONTROL_ROOM,
                    )
                },
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProPaywallSheet(
    entitlement: EntitlementState,
    onSelectPlan: (ProPlanTier) -> Unit,
    onRestorePurchases: () -> Unit,
    onEnablePreviewPro: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("EchoRoom Pro Studio", style = MaterialTheme.typography.headlineMedium)
            Text(
                text = "• Gemini 2.5 Flash room-photo acoustic treatment planner\n" +
                    "• Client-ready branded PDF acoustic reports\n" +
                    "• Multi-room before/after comparison & custom Sabine presets\n" +
                    "• Multi-device EchoRoom Cloud workspace sync",
                style = MaterialTheme.typography.bodyMedium,
            )

            entitlement.products.forEach { product ->
                PaywallTierRow(product = product, onClick = { onSelectPlan(product.tier) })
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onRestorePurchases) {
                    Text("Restore Purchases")
                }
                if (BuildConfig.DEBUG || !BuildConfig.BILLING_ENABLED) {
                    TextButton(
                        onClick = {
                            onEnablePreviewPro()
                            onDismiss()
                        },
                    ) {
                        Text("Enable Test Preview")
                    }
                }
            }
        }
    }
}

@Composable
private fun PaywallTierRow(
    product: ProProductUi,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (product.tier.isHighlighted) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
            ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.tier.title, style = MaterialTheme.typography.titleMedium)
                Text(product.tier.cadenceLabel, style = MaterialTheme.typography.bodyMedium)
            }
            AssistChip(
                onClick = onClick,
                label = { Text(product.formattedPrice, style = MonoTabularStyle) },
            )
        }
    }
}
