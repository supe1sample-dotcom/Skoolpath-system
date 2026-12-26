package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ConductorEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetConfirmDialog
import com.example.ui.components.FleetFormDialog
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.launch

@Composable
fun ViewConductorScreen(
    conductor: ConductorEntity?,
    isProcessing: Boolean,
    onBackClick: () -> Unit,
    onUpdateConductor: (
        conductor: ConductorEntity,
        newName: String,
        newPhone: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit,
    onGenerateTempPassword: () -> String,
    onToggleConductorStatus: (ConductorEntity, onComplete: (String) -> Unit) -> Unit,
    onDeleteConductor: (Long) -> Unit
) {
    val colors = MaterialTheme.fleetColors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showEditDialog by remember { mutableStateOf(false) }
    var editName by rememberSaveable { mutableStateOf("") }
    var editPhone by rememberSaveable { mutableStateOf("") }
    var editError by rememberSaveable { mutableStateOf<String?>(null) }

    // Temporary password is never persisted or left visible once dialog closes/disposes
    var tempPassword by remember { mutableStateOf<String?>(null) }
    var tempPasswordCopied by remember { mutableStateOf(false) }

    var showConfirmStatusDialog by remember { mutableStateOf(false) }
    var showConfirmDeleteDialog by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            tempPassword = null
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surface
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .background(MaterialTheme.colorScheme.surface)
        ) {
            FleetTopHeader(
                title = "View Conductor",
                subtitle = "Account & trip history",
                onBackClick = onBackClick,
                backContentDescription = "Back to Conductors"
            ) {
                if (conductor != null) {
                    FleetHeaderActionButton(
                        label = "Edit",
                        icon = Icons.Filled.Edit,
                        onClick = {
                            editName = conductor.fullName
                            editPhone = conductor.phone
                            editError = null
                            showEditDialog = true
                        },
                        testTag = "edit_conductor_button"
                    )
                }
            }

            if (conductor == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                return@Scaffold
            }

            val (badgeBg, badgeFg) = statusBadgeColors(conductor.status)
            val isActive = conductor.status == "Active"

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Conductor Summary Card
                    FleetCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = conductor.fullName,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = conductor.conductorCode,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.mutedText
                                )
                            }
                            StatusBadge(
                                label = conductor.status,
                                containerColor = badgeBg,
                                contentColor = badgeFg
                            )
                        }
                    }

                    // Account & Trip Info Card
                    FleetCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Account information",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Phone number",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.mutedText
                                        )
                                        Text(
                                            text = conductor.phone,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Current assigned trip",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.mutedText
                                        )
                                        Text(
                                            text = conductor.currentTrip,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Previous trip assignments",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.mutedText
                                        )
                                        if (conductor.previousTrips.isEmpty()) {
                                            Text(
                                                text = "No previous trip assignments.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.mutedText
                                            )
                                        } else {
                                            conductor.previousTrips.forEach { tripLabel ->
                                                Text(
                                                    text = "•  $tripLabel",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Account Actions (2 buttons side-by-side)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (!isProcessing) {
                                    scope.launch { snackbarHostState.showSnackbar("School administrator access required") }
                                    tempPasswordCopied = false
                                }
                            },
                            enabled = !isProcessing,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, colors.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = colors.surfaceCard,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("reset_password_button")
                        ) {
                            Text(text = "Reset Password", style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = {
                                if (!isProcessing) {
                                    showConfirmStatusDialog = true
                                }
                            },
                            enabled = !isProcessing,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isActive) colors.errorTint else colors.successTint,
                                contentColor = if (isActive) colors.onErrorTint else colors.onSuccessTint
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("toggle_conductor_status_button")
                        ) {
                            Text(
                                text = if (isActive) "Disable Account" else "Enable Account",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!isProcessing) {
                                showConfirmDeleteDialog = true
                            }
                        },
                        enabled = !isProcessing,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.errorTint,
                            contentColor = colors.onErrorTint
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("delete_conductor_button")
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Delete Conductor", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    // Edit Conductor Dialog
    if (showEditDialog && conductor != null) {
        FleetFormDialog(
            title = "Edit Conductor",
            onDismiss = { if (!isProcessing) showEditDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showEditDialog = false },
                    enabled = !isProcessing,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        onUpdateConductor(conductor, editName, editPhone) { result ->
                            result.onSuccess {
                                showEditDialog = false
                                scope.launch {
                                    snackbarHostState.showSnackbar("Conductor details updated.")
                                }
                            }.onFailure { err ->
                                editError = err.message
                            }
                        }
                    },
                    enabled = !isProcessing,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("save_conductor_edit_button")
                ) {
                    Text(text = "Save Changes", style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            if (!editError.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.errorTint,
                    contentColor = colors.onErrorTint,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = editError!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Full name *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = editName,
                    onValueChange = {
                        editName = it
                        editError = null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_conductor_name_input")
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Phone number *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = editPhone,
                    onValueChange = {
                        editPhone = it
                        editError = null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_conductor_phone_input")
                )
            }
        }
    }

    // Temporary Password Modal (cleared immediately when dismissed)
    if (tempPassword != null) {
        FleetFormDialog(
            title = "Temporary Password Issued",
            onDismiss = { tempPassword = null },
            footer = {
                Button(
                    onClick = { tempPassword = null },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("temp_password_done_button")
                ) {
                    Text(text = "Done", style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            Text(
                text = "Share this one-time password with the conductor. They will be required to change it on first login.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.infoTint,
                contentColor = colors.onInfoTint,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tempPassword.orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Temporary Password", tempPassword.orEmpty()))
                            tempPasswordCopied = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("copy_temp_password_button")
                    ) {
                        Text(
                            text = if (tempPasswordCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // Disable / Enable Account Confirmation Dialog
    if (showConfirmStatusDialog && conductor != null) {
        val willDisable = conductor.status == "Active"
        FleetConfirmDialog(
            title = if (willDisable) "Disable Conductor Account" else "Enable Conductor Account",
            message = if (willDisable) {
                "Are you sure you want to disable ${conductor.fullName}'s account?"
            } else {
                "Re-enable ${conductor.fullName}'s conductor account?"
            },
            supportingText = if (willDisable) {
                "The conductor will no longer be able to sign in. Existing trip history is preserved."
            } else {
                "The conductor will regain access to the Bus App."
            },
            confirmLabel = if (willDisable) "Disable Account" else "Enable Account",
            confirmColor = if (willDisable) MaterialTheme.colorScheme.error else colors.success,
            confirmContentColor = MaterialTheme.colorScheme.onError,
            isProcessing = isProcessing,
            onDismiss = { showConfirmStatusDialog = false },
            onConfirm = {
                onToggleConductorStatus(conductor) { nextStatus ->
                    showConfirmStatusDialog = false
                    scope.launch {
                        snackbarHostState.showSnackbar("Conductor account is now $nextStatus.")
                    }
                }
            }
        )
    }

    if (showConfirmDeleteDialog && conductor != null) {
        FleetConfirmDialog(
            title = "Delete Conductor",
            message = "Are you sure you want to delete ${conductor.fullName}?",
            supportingText = "This permanently removes the conductor from the fleet directory.",
            confirmLabel = "Delete Conductor",
            isProcessing = isProcessing,
            onDismiss = { showConfirmDeleteDialog = false },
            onConfirm = {
                showConfirmDeleteDialog = false
                onDeleteConductor(conductor.id)
            }
        )
    }
}
