package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusEntity
import com.example.data.local.ConductorEntity
import com.example.data.local.TripEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetDropdownSelector
import com.example.ui.components.FleetFormDialog
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetInfoBanner
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.LongPressHoldActionButton
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.launch

@Composable
fun ConductorManagementScreen(
    conductors: List<ConductorEntity>,
    buses: List<BusEntity> = emptyList(),
    trips: List<TripEntity> = emptyList(),
    isProcessing: Boolean,
    onBackClick: () -> Unit,
    onConductorClick: (ConductorEntity) -> Unit,
    onGenerateTempPassword: () -> String,
    onAddConductor: (fullName: String, phone: String, username: String, onResult: (Result<Long>) -> Unit) -> Unit,
    onUpdateConductor: (
        conductor: ConductorEntity,
        newName: String,
        newPhone: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, _, _, onRes -> onRes(Result.success(Unit)) },
    onToggleConductorStatus: (ConductorEntity, onComplete: (String) -> Unit) -> Unit = { c, onDone ->
        onDone(if (c.status == "Active") "Disabled" else "Active")
    }
) {
    val colors = MaterialTheme.fleetColors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Search & Filters
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var busFilter by rememberSaveable { mutableStateOf("All") }
    var statusFilter by rememberSaveable { mutableStateOf("All") }

    // Add / Edit Conductor Modal State
    var showFormDialog by remember { mutableStateOf(false) }
    var editingConductor by remember { mutableStateOf<ConductorEntity?>(null) }
    var fullName by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var addTempPass by remember { mutableStateOf<String?>(null) }
    var addCopied by remember { mutableStateOf(false) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }

    // Standalone Temporary Password Modal triggered by 2.5s hold Password Reset
    var resetPasswordModalValue by remember { mutableStateOf<Pair<String, String>?>(null) }
    var resetCopied by remember { mutableStateOf(false) }

    val assignedBusByConductor = remember(conductors, buses, trips) {
        conductors.associate { conductor ->
            val fromBus = buses.firstOrNull {
                it.conductorName.equals(conductor.fullName, ignoreCase = true)
            }?.busNumber
            val fromTrip = trips.firstOrNull {
                it.conductorName.equals(conductor.fullName, ignoreCase = true) &&
                    (it.status == "Ongoing" || it.status == "Scheduled")
            }?.busNumber
            conductor.id to (fromBus ?: fromTrip ?: "Unassigned")
        }
    }

    val busFilterOptions = remember(buses, assignedBusByConductor) {
        val busNames = (buses.map { it.busNumber } + assignedBusByConductor.values.filter { it != "Unassigned" })
            .distinct()
            .sorted()
        listOf("All" to "All Buses", "Unassigned" to "Unassigned") + busNames.map { it to it }
    }

    val filteredConductors = remember(conductors, searchQuery, busFilter, statusFilter, assignedBusByConductor) {
        val q = searchQuery.trim()
        conductors.filter { cond ->
            val assignedBus = assignedBusByConductor[cond.id] ?: "Unassigned"
            val matchQuery = q.isEmpty() ||
                cond.fullName.contains(q, ignoreCase = true) ||
                cond.conductorCode.contains(q, ignoreCase = true) ||
                cond.phone.contains(q, ignoreCase = true)
            val matchBus = busFilter == "All" || assignedBus.equals(busFilter, ignoreCase = true)
            val matchStatus = statusFilter == "All" || cond.status.equals(statusFilter, ignoreCase = true)
            matchQuery && matchBus && matchStatus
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
                title = "Conductor Management",
                subtitle = "${conductors.count { it.status == "Active" }} active • ${conductors.size} total",
                onBackClick = onBackClick,
                backContentDescription = "Back to More"
            ) {
                FleetHeaderActionButton(
                    label = "Add Conductor",
                    icon = Icons.Filled.PersonAdd,
                    onClick = {
                        scope.launch { snackbarHostState.showSnackbar("School administrator access required") }
                    },
                    testTag = "add_conductor_button"
                )
            }

            // Search & Assigned Bus + Status Filters
            Surface(
                color = colors.surfaceCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, ID (con-01), or phone...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = colors.mutedText
                            )
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = colors.borderStrong,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("conductor_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1.3f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("All", "Active", "Disabled").forEach { option ->
                                val isSelected = statusFilter == option
                                val chipBg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    animationSpec = tween(150),
                                    label = "condStatusBg"
                                )
                                val chipFg by animateColorAsState(
                                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    animationSpec = tween(150),
                                    label = "condStatusFg"
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = chipBg,
                                    contentColor = chipFg,
                                    border = if (isSelected) null else BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .clip(CircleShape)
                                        .clickable { statusFilter = option }
                                        .testTag("conductor_filter_status_$option")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        FleetDropdownSelector(
                            label = "",
                            selectedValue = busFilter,
                            displayText = busFilterOptions.find { it.first == busFilter }?.second ?: "All Buses",
                            options = busFilterOptions,
                            onSelect = { busFilter = it },
                            testTag = "conductor_filter_bus",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            HorizontalDivider(color = colors.border)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .widthIn(max = 840.dp)
                        .fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(contentType = "safety_banner") {
                        FleetInfoBanner(
                            icon = Icons.Filled.Key,
                            title = "Safety Hold Controls",
                            message = "Only school administrators can change staff accounts or passwords.",
                            testTag = "conductor_safety_banner"
                        )
                    }

                    if (filteredConductors.isEmpty()) {
                        item(contentType = "empty") {
                            FleetCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("conductor_management_empty_card"),
                                contentPadding = PaddingValues(24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Badge,
                                        contentDescription = null,
                                        tint = colors.mutedText,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (conductors.isEmpty()) "No conductors added" else "No matching conductors",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (searchQuery.isNotBlank() || busFilter != "All" || statusFilter != "All") {
                                        OutlinedButton(
                                            onClick = {
                                                searchQuery = ""
                                                busFilter = "All"
                                                statusFilter = "All"
                                            },
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(1.dp, colors.borderStrong),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("conductor_clear_filters_button")
                                        ) {
                                            Text("Clear Filters", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredConductors, key = { it.id }, contentType = { "conductor_card" }) { conductor ->
                            val assignedBus = assignedBusByConductor[conductor.id] ?: "Unassigned"
                            HorizontalConductorCard(
                                conductor = conductor,
                                assignedBus = assignedBus,
                                isProcessing = isProcessing,
                                onCardClick = { onConductorClick(conductor) },
                                onEditClick = {
                                    editingConductor = conductor
                                    fullName = conductor.fullName
                                    phone = conductor.phone
                                    username = conductor.username
                                    addTempPass = null
                                    formError = null
                                    showFormDialog = true
                                },
                                onHoldResetPassword = {
                        scope.launch { snackbarHostState.showSnackbar("School administrator access required") }
                                },
                                onHoldToggleStatus = {
                                    onToggleConductorStatus(conductor) { nextStatus ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar("${conductor.fullName} is now $nextStatus.")
                                        }
                                    }
                                },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Conductor Modal
    if (showFormDialog) {
        val editingTarget = editingConductor
        val isEditing = editingTarget != null
        FleetFormDialog(
            title = if (isEditing) "Edit Conductor" else "Add Conductor",
            onDismiss = {
                if (!isProcessing) {
                    addTempPass = null
                    showFormDialog = false
                }
            },
            footer = {
                OutlinedButton(
                    onClick = {
                        addTempPass = null
                        showFormDialog = false
                    },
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
                        val trimmedName = fullName.trim()
                        if (editingTarget == null) {
                            onAddConductor(fullName, phone, username) { result ->
                                result.onSuccess {
                                    addTempPass = null
                                    showFormDialog = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Account created for $trimmedName.")
                                    }
                                }.onFailure { err ->
                                    formError = err.message
                                }
                            }
                        } else {
                            onUpdateConductor(editingTarget, fullName, phone) { result ->
                                result.onSuccess {
                                    showFormDialog = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Conductor details updated for $trimmedName.")
                                    }
                                }.onFailure { err ->
                                    formError = err.message
                                }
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
                        .testTag("create_conductor_button")
                ) {
                    Text(
                        text = if (isEditing) "Save Changes" else "Create Account",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        ) {
            if (!formError.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.errorTint,
                    contentColor = colors.onErrorTint,
                    modifier = Modifier.fillMaxWidth().testTag("conductor_form_error")
                ) {
                    Text(
                        text = formError!!,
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
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        formError = null
                    },
                    placeholder = { Text("e.g. Vikram Das") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_conductor_name")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Phone number *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        formError = null
                    },
                    placeholder = { Text("e.g. +91 98450 11223") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_conductor_phone")
                )
            }

            if (!isEditing) {
                Text("The school assigns a conductor ID when the account is created.")

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.infoTint,
                    contentColor = colors.onInfoTint,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Temporary password",
                                style = MaterialTheme.typography.labelMedium
                            )
                            TextButton(
                                onClick = {
                                    addTempPass = onGenerateTempPassword()
                                    addCopied = false
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                            ) {
                                Text(
                                    text = "Generate",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    textDecoration = TextDecoration.Underline
                                )
                            }
                        }

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = addTempPass.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                TextButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Temporary Password", addTempPass.orEmpty()))
                                        addCopied = true
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                                ) {
                                    Text(
                                        text = if (addCopied) "Copied" else "Copy",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Shown once. Conductor must change password on first login.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    // Temporary Password Issued Modal (from 2.5s hold Password Reset)
    resetPasswordModalValue?.let { (condName, issuedPassword) ->
        FleetFormDialog(
            title = "Password Reset: $condName",
            onDismiss = { resetPasswordModalValue = null },
            footer = {
                Button(
                    onClick = { resetPasswordModalValue = null },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("conductor_reset_done_button")
                ) {
                    Text(text = "Done", style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            Text(
                text = "Share this one-time temporary password with $condName. They must set a new password on next login.",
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
                        text = issuedPassword,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace
                    )
                    TextButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Temporary Password", issuedPassword))
                            resetCopied = true
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp)
                    ) {
                        Text(
                            text = if (resetCopied) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalConductorCard(
    conductor: ConductorEntity,
    assignedBus: String,
    isProcessing: Boolean,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onHoldResetPassword: () -> Unit,
    onHoldToggleStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    val (badgeBg, badgeFg) = statusBadgeColors(conductor.status)
    val isActive = conductor.status == "Active"

    FleetCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("conductor_card_${conductor.id}"),
        contentPadding = PaddingValues(14.dp),
        onClick = onCardClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Horizontal Header Row: ID Code + Full Name + Phone + Status + Edit + Details Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = conductor.conductorCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = colors.mutedText
                        )
                        StatusBadge(
                            label = conductor.status,
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                    }
                    Text(
                        text = conductor.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = conductor.phone,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("conductor_edit_${conductor.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${conductor.fullName}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "View ${conductor.fullName}",
                    tint = colors.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Horizontal Assignment Strip: Assigned Bus | Current Trip
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assigned bus",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = if (assignedBus == "Unassigned") "--" else assignedBus,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1.4f)) {
                        Text(
                            text = "Current trip",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = conductor.currentTrip,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 2.5-second Long-Press Safety Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LongPressHoldActionButton(
                    label = "Hold Reset Pass",
                    icon = Icons.Filled.Key,
                    containerColor = colors.surfaceCard,
                    contentColor = MaterialTheme.colorScheme.primary,
                    progressColor = MaterialTheme.colorScheme.primary,
                    borderColor = colors.borderStrong,
                    enabled = !isProcessing,
                    holdDurationMs = 2500L,
                    testTag = "conductor_hold_reset_${conductor.id}",
                    onHoldComplete = onHoldResetPassword,
                    modifier = Modifier.weight(1f)
                )

                LongPressHoldActionButton(
                    label = if (isActive) "Hold Disable" else "Hold Enable",
                    icon = if (isActive) Icons.Filled.Block else Icons.Filled.CheckCircle,
                    containerColor = if (isActive) colors.errorTint else colors.successTint,
                    contentColor = if (isActive) colors.onErrorTint else colors.onSuccessTint,
                    progressColor = if (isActive) MaterialTheme.colorScheme.error else colors.success,
                    borderColor = if (isActive) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else colors.success.copy(alpha = 0.45f),
                    enabled = !isProcessing,
                    holdDurationMs = 2500L,
                    testTag = "conductor_hold_toggle_${conductor.id}",
                    onHoldComplete = onHoldToggleStatus,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
