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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.northfield.echoroom.BuildConfig
import com.northfield.echoroom.R
import com.northfield.echoroom.billing.EntitlementState
import com.northfield.echoroom.billing.ProPlanTier
import com.northfield.echoroom.billing.ProProductUi
import com.northfield.echoroom.domain.RoomPurpose
import com.northfield.echoroom.ui.EchoRoomUiState
import com.northfield.echoroom.ui.cadenceRes
import com.northfield.echoroom.ui.theme.MonoTabularStyle
import com.northfield.echoroom.ui.titleRes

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
                    text = stringResource(R.string.label_room_profiles),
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
                    Text(stringResource(R.string.action_new_room))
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
                        text = stringResource(R.string.pro_card_subtitle),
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
                    Text(
                        if (entitlement.isPaidPro) {
                            stringResource(R.string.action_manage_pro)
                        } else {
                            stringResource(R.string.action_upgrade_pro)
                        },
                    )
                }
                OutlinedButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier.testTag("btn_restore_purchases"),
                ) {
                    Text(stringResource(R.string.action_restore_purchases))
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
                text = stringResource(R.string.label_preview_pro),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                text = stringResource(R.string.preview_pro_subtitle),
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
            Text(stringResource(R.string.label_audio_preferences), style = MaterialTheme.typography.titleMedium)

            SettingSwitchRow(
                title = stringResource(R.string.label_unprocessed_mic),
                subtitle =
                    if (state.supportsUnprocessedAudio) {
                        stringResource(R.string.unprocessed_supported_subtitle)
                    } else {
                        stringResource(R.string.unprocessed_fallback_subtitle)
                    },
                checked = state.preferences.preferUnprocessedAudio,
                onCheckedChange = onSetUnprocessed,
                tag = "switch_unprocessed_audio",
            )

            SettingSwitchRow(
                title = stringResource(R.string.label_metric_units),
                subtitle = stringResource(R.string.metric_units_subtitle),
                checked = state.preferences.useMetricUnits,
                onCheckedChange = onSetMetricUnits,
                tag = "switch_metric_units",
            )

            SettingSwitchRow(
                title = stringResource(R.string.label_dynamic_color),
                subtitle = stringResource(R.string.dynamic_color_subtitle),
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
                        text = stringResource(R.string.label_cal_file_pts, curve.name, curve.points.size),
                        style = MonoTabularStyle,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearMicCalibration) {
                        Text(stringResource(R.string.action_clear))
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
                    text = stringResource(R.string.label_cloud_sync_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Outlined.CloudSync, contentDescription = null)
            }
            Text(
                text = state.cloudAccount.statusMessage ?: stringResource(R.string.cloud_offline_first),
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
            title = { Text(stringResource(R.string.dialog_delete_cloud_title)) },
            text = { Text(stringResource(R.string.dialog_delete_cloud_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteCloud = false
                        onDeleteCloudData()
                    },
                ) {
                    Text(stringResource(R.string.action_delete_cloud))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCloud = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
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
                Text(stringResource(R.string.action_google_signin))
            }
        } else {
            OutlinedButton(onClick = onSignOut) {
                Text(stringResource(R.string.action_sign_out))
            }
            OutlinedButton(
                onClick = onRequestDeleteCloud,
                enabled = !state.cloudAccount.isSyncing,
                modifier = Modifier.testTag("btn_delete_cloud_data"),
            ) {
                Text(stringResource(R.string.action_delete_cloud_sign_out))
            }
        }

        if (state.entitlement.isProActive) {
            Button(
                onClick = onCloudSync,
                enabled = !state.cloudAccount.isSyncing,
                modifier = Modifier.testTag("btn_cloud_sync"),
            ) {
                Text(
                    if (state.cloudAccount.isSyncing) {
                        stringResource(R.string.label_syncing)
                    } else {
                        stringResource(R.string.action_sync_cloud)
                    },
                )
            }
        } else {
            OutlinedButton(onClick = onOpenPaywall) {
                Text(stringResource(R.string.action_cloud_sync_pro))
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
        title = { Text(stringResource(R.string.dialog_create_room_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_room_name)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = lengthText,
                    onValueChange = { lengthText = it },
                    label = { Text(stringResource(R.string.field_length_ft)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = widthText,
                    onValueChange = { widthText = it },
                    label = { Text(stringResource(R.string.field_width_ft)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text(stringResource(R.string.field_height_ft)) },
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
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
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
            Text(stringResource(R.string.paywall_title), style = MaterialTheme.typography.headlineMedium)
            Text(
                text = stringResource(R.string.paywall_features_list),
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
                    Text(stringResource(R.string.action_restore_purchases))
                }
                if (BuildConfig.DEBUG || !BuildConfig.BILLING_ENABLED) {
                    TextButton(
                        onClick = {
                            onEnablePreviewPro()
                            onDismiss()
                        },
                    ) {
                        Text(stringResource(R.string.action_enable_test_preview))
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
                Text(stringResource(product.tier.titleRes()), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(product.tier.cadenceRes()), style = MaterialTheme.typography.bodyMedium)
            }
            AssistChip(
                onClick = onClick,
                label = { Text(product.formattedPrice, style = MonoTabularStyle) },
            )
        }
    }
}
