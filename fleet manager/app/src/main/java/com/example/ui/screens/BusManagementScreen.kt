package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BusEntity
import com.example.data.local.TripEntity
import com.example.data.seed.FleetSeedData
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetConfirmDialog
import com.example.ui.components.FleetDropdownSelector
import com.example.ui.components.FleetFormDialog
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BusManagementScreen(
    schoolId: String,
    buses: List<BusEntity>,
    trips: List<TripEntity> = emptyList(),
    isProcessing: Boolean,
    onBackClick: () -> Unit,
    onBusClick: (BusEntity) -> Unit,
    onAddBus: (
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        onResult: (Result<Long>) -> Unit
    ) -> Unit,
    onUpdateBus: (
        bus: BusEntity,
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, _, _, _, _, _, onRes -> onRes(Result.success(Unit)) },
    onDeleteBus: (Long, (Result<Unit>) -> Unit) -> Unit = { _, onRes -> onRes(Result.success(Unit)) },
    onRefreshEta: (Long, String) -> Unit = { _, _ -> },
    onOpenLiveLocation: (String) -> Unit = {},
    onOpenTripsForBus: (String) -> Unit = {}
) {
    val colors = MaterialTheme.fleetColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activeStatusFilter by rememberSaveable { mutableStateOf("All") }

    // Add / Edit Bus modal state
    var showFormDialog by remember { mutableStateOf(false) }
    var editingBus by remember { mutableStateOf<BusEntity?>(null) }
    var busNumInput by rememberSaveable { mutableStateOf("") }
    var regNumInput by rememberSaveable { mutableStateOf("") }
    var statusInput by rememberSaveable { mutableStateOf("Online") }
    var tripTypeInput by rememberSaveable { mutableStateOf("Pickup") }
    var capacityInput by rememberSaveable { mutableStateOf("28") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }

    // Delete modal & Students preview modal
    var deletingBus by remember { mutableStateOf<BusEntity?>(null) }
    var studentsPreviewBus by remember { mutableStateOf<BusEntity?>(null) }

    val filterCounts = remember(buses) {
        listOf(
            "All" to buses.size,
            "Online" to buses.count { it.status == "Online" },
            "Inactive" to buses.count { it.status == "Inactive" },
            "Offline" to buses.count { it.status == "Offline" }
        )
    }

    val filteredBuses = remember(buses, activeStatusFilter) {
        if (activeStatusFilter == "All") buses
        else buses.filter { it.status == activeStatusFilter }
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
                title = "Bus Management",
                subtitle = "School ID: $schoolId • ${buses.size} ${if (buses.size == 1) "bus" else "buses"}",
                onBackClick = onBackClick,
                backContentDescription = "Back to More"
            ) {
                FleetHeaderActionButton(
                    label = "Add New Bus",
                    icon = Icons.Filled.Add,
                    onClick = {
                        editingBus = null
                        busNumInput = ""
                        regNumInput = ""
                        statusInput = "Offline"
                        tripTypeInput = "Pickup"
                        capacityInput = "28"
                        formError = null
                        showFormDialog = true
                    },
                    testTag = "add_bus_button"
                )
            }

            // Online / Inactive / Offline filter strip with counts
            Surface(
                color = colors.surfaceCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    filterCounts.forEach { (filterName, count) ->
                        val isActive = activeStatusFilter == filterName
                        val chipBg by animateColorAsState(
                            targetValue = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            animationSpec = tween(150),
                            label = "busFilterBg"
                        )
                        val chipFg by animateColorAsState(
                            targetValue = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            animationSpec = tween(150),
                            label = "busFilterFg"
                        )
                        Surface(
                            shape = CircleShape,
                            color = chipBg,
                            contentColor = chipFg,
                            border = if (isActive) null else BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable { activeStatusFilter = filterName }
                                .testTag("bus_filter_$filterName")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "$filterName ($count)",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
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
                    if (filteredBuses.isEmpty()) {
                        item {
                            FleetCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("bus_management_empty_card"),
                                contentPadding = PaddingValues(24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DirectionsBus,
                                        contentDescription = null,
                                        tint = colors.mutedText,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = if (buses.isEmpty()) "No buses registered" else "No buses in $activeStatusFilter filter",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (buses.isEmpty()) {
                                            "Tap Add New Bus in the header to register a vehicle."
                                        } else {
                                            "Switch filters to see other registered buses."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText
                                    )
                                    if (activeStatusFilter != "All") {
                                        OutlinedButton(
                                            onClick = { activeStatusFilter = "All" },
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(1.dp, colors.borderStrong),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("bus_clear_filters_button")
                                        ) {
                                            Text(text = "Show All Buses", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredBuses, key = { it.id }) { bus ->
                            val hasActiveTrip = trips.any {
                                it.busNumber.equals(bus.busNumber, ignoreCase = true) && it.status == "Ongoing"
                            }
                            HorizontalBusCard(
                                bus = bus,
                                hasActiveTrip = hasActiveTrip,
                                onCardClick = { onBusClick(bus) },
                                onEditClick = {
                                    editingBus = bus
                                    busNumInput = bus.busNumber
                                    regNumInput = bus.registrationNumber
                                    statusInput = bus.status
                                    tripTypeInput = bus.currentTripType
                                    capacityInput = bus.capacityCount.toString()
                                    formError = null
                                    showFormDialog = true
                                },
                                onDeleteClick = {
                                    deletingBus = bus
                                },
                                onRefreshEta = {
                                    val now = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                                    onRefreshEta(bus.id, now)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Refresh requested for ${bus.busNumber}.")
                                    }
                                },
                                onLiveLocation = { onOpenLiveLocation(bus.busNumber) },
                                onStudents = { studentsPreviewBus = bus },
                                onTrips = { onOpenTripsForBus(bus.busNumber) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    // Add / Edit Bus Modal
    if (showFormDialog) {
        val isEditing = editingBus != null
        FleetFormDialog(
            title = if (isEditing) "Edit Bus" else "Add New Bus",
            onDismiss = { if (!isProcessing) showFormDialog = false },
            footer = {
                OutlinedButton(
                    onClick = { showFormDialog = false },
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
                        val cap = capacityInput.trim().toIntOrNull() ?: -1
                        val target = editingBus
                        if (target == null) {
                            val addedBusNumber = busNumInput.trim()
                            onAddBus(
                                busNumInput,
                                regNumInput,
                                statusInput,
                                tripTypeInput,
                                cap
                            ) { result ->
                                result.onSuccess {
                                    showFormDialog = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("$addedBusNumber added to fleet.")
                                    }
                                }.onFailure { err -> formError = err.message }
                            }
                        } else {
                            onUpdateBus(
                                target,
                                busNumInput,
                                regNumInput,
                                statusInput,
                                tripTypeInput,
                                cap
                            ) { result ->
                                result.onSuccess {
                                    showFormDialog = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("${busNumInput.trim()} updated.")
                                    }
                                }.onFailure { err -> formError = err.message }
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
                        .testTag("save_bus_button")
                ) {
                    Text(
                        text = if (isEditing) "Save Changes" else "Save Bus",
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
                    modifier = Modifier.fillMaxWidth().testTag("bus_form_error")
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
                    text = "Bus number *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = busNumInput,
                    onValueChange = {
                        busNumInput = it
                        formError = null
                    },
                    placeholder = { Text("e.g. Bus 21") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_bus_number")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Vehicle registration number *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = regNumInput,
                    onValueChange = {
                        regNumInput = it
                        formError = null
                    },
                    placeholder = { Text("e.g. KA-01-F-8890") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_reg_number")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FleetDropdownSelector(
                    label = "Status",
                    selectedValue = statusInput,
                    displayText = statusInput,
                    options = listOf("Online" to "Online", "Inactive" to "Inactive", "Offline" to "Offline"),
                    onSelect = { statusInput = it },
                    testTag = "bus_status_dropdown",
                    modifier = Modifier.weight(1f)
                )
                FleetDropdownSelector(
                    label = "Trip type",
                    selectedValue = tripTypeInput,
                    displayText = tripTypeInput,
                    options = listOf("Pickup" to "Pickup", "Drop" to "Drop"),
                    onSelect = { tripTypeInput = it },
                    testTag = "bus_trip_type_dropdown",
                    modifier = Modifier.weight(1f)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Seat capacity *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = capacityInput,
                    onValueChange = {
                        capacityInput = it
                        formError = null
                    },
                    placeholder = { Text("e.g. 28") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_bus_capacity")
                )
            }
        }
    }

    // Delete Bus Confirmation (blocks deletion when active trip exists)
    deletingBus?.let { bus ->
        val activeTrip = trips.firstOrNull {
            it.busNumber.equals(bus.busNumber, ignoreCase = true) && it.status == "Ongoing"
        }
        if (activeTrip != null) {
            FleetFormDialog(
                title = "Cannot Delete ${bus.busNumber}",
                onDismiss = { deletingBus = null },
                footer = {
                    Button(
                        onClick = { deletingBus = null },
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("bus_delete_blocked_ok")
                    ) {
                        Text(text = "Understood", style = MaterialTheme.typography.labelLarge)
                    }
                }
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.errorTint,
                    contentColor = colors.onErrorTint,
                    modifier = Modifier.fillMaxWidth().testTag("bus_delete_blocked_banner")
                ) {
                    Text(
                        text = "${bus.busNumber} currently has active trip \"${activeTrip.name}\" running. Complete or disable the active trip before deleting this bus.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        } else {
            FleetConfirmDialog(
                title = "Delete ${bus.busNumber}?",
                message = "Remove ${bus.busNumber} (${bus.registrationNumber}) from the fleet?",
                supportingText = "This bus has no active trips and will be removed permanently.",
                confirmLabel = "Delete Bus",
                isProcessing = isProcessing,
                onDismiss = { deletingBus = null },
                onConfirm = {
                    val targetId = bus.id
                    val label = bus.busNumber
                    deletingBus = null
                    onDeleteBus(targetId) { result ->
                        scope.launch {
                            result.onSuccess {
                                snackbarHostState.showSnackbar("$label removed from fleet.")
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Unable to delete bus.")
                            }
                        }
                    }
                }
            )
        }
    }

    // Students Roster Preview Modal (Sample data clearly marked)
    studentsPreviewBus?.let { bus ->
        val students = FleetSeedData.studentsForBus(bus.busNumber)
        FleetFormDialog(
            title = "${bus.busNumber} — Students",
            onDismiss = { studentsPreviewBus = null },
            footer = {
                Button(
                    onClick = { studentsPreviewBus = null },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bus_students_close_button")
                ) {
                    Text(text = "Close", style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.infoTint,
                contentColor = colors.onInfoTint,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Boarded ${bus.boardedLabel} / ${bus.capacityCount} seats • Authorized attendance only.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(10.dp)
                )
            }
            students.forEach { student ->
                val (sBg, sFg) = if (student.isBoarded) {
                    colors.successTint to colors.onSuccessTint
                } else {
                    colors.warningTint to colors.onWarningTint
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = student.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${student.grade} • ${student.id}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }
                        StatusBadge(
                            label = student.stopName,
                            containerColor = sBg,
                            contentColor = sFg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalBusCard(
    bus: BusEntity,
    hasActiveTrip: Boolean,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onRefreshEta: () -> Unit,
    onLiveLocation: () -> Unit,
    onStudents: () -> Unit,
    onTrips: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    val (badgeBg, badgeFg) = statusBadgeColors(bus.status)

    FleetCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bus_card_${bus.id}"),
        contentPadding = PaddingValues(14.dp),
        onClick = onCardClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Horizontal Top Row: Vehicle Badge + Key Details + Status & Edit/Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = colors.infoTint,
                    contentColor = colors.onInfoTint,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = bus.shortNumber,
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = bus.busNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusBadge(
                            label = bus.status,
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                    }
                    Text(
                        text = "${bus.registrationNumber} • ${bus.currentTripType} • ${bus.boardedLabel}/${bus.capacityCount} seats",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bus_edit_${bus.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit ${bus.busNumber}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bus_delete_${bus.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = if (hasActiveTrip) "Delete ${bus.busNumber} blocked while trip active" else "Delete ${bus.busNumber}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Horizontal Middle Metrics Strip: Conductor + Trip + ETA + Refresh ETA
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Trip: ${bus.currentTripName}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Conductor: ${bus.conductorName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = bus.etaText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = bus.lastGpsTime,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = colors.mutedText
                            )
                        }
                        IconButton(
                            onClick = onRefreshEta,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bus_refresh_eta_${bus.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh ETA for ${bus.busNumber}",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }

            // Horizontal Quick Action Strip: Live Location, Students, Routes, Trips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BusQuickActionButton(
                    icon = Icons.Filled.Map,
                    label = "Live Location",
                    onClick = onLiveLocation,
                    testTag = "bus_action_location_${bus.id}"
                )
                BusQuickActionButton(
                    icon = Icons.Filled.Groups,
                    label = "Students",
                    onClick = onStudents,
                    testTag = "bus_action_students_${bus.id}"
                )
                BusQuickActionButton(
                    icon = Icons.Filled.AltRoute,
                    label = "Trips",
                    onClick = onTrips,
                    testTag = "bus_action_trips_${bus.id}"
                )
            }
        }
    }
}

@Composable
private fun BusQuickActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.fleetColors
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceCard,
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(1.dp, colors.borderStrong),
        modifier = Modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}
