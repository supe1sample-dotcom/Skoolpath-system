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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.launch

@Composable
fun TripManagementScreen(
    trips: List<TripEntity>,
    buses: List<BusEntity> = emptyList(),
    conductors: List<ConductorEntity> = emptyList(),
    initialBusFilter: String? = null,
    isProcessing: Boolean = false,
    onBackClick: () -> Unit,
    onTripClick: (TripEntity) -> Unit,
    onAddTrip: (
        name: String,
        tripType: String,
        busNumber: String,
        conductorName: String,
        status: String,
        onResult: (Result<Long>) -> Unit
    ) -> Unit = { _, _, _, _, _, onRes -> onRes(Result.success(0L)) },
    onUpdateTrip: (
        trip: TripEntity,
        newName: String,
        newType: String,
        newBus: String,
        newConductor: String,
        newStatus: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit = { _, _, _, _, _, _, onRes -> onRes(Result.success(Unit)) },
    onSetTripStatus: (TripEntity, String, (Result<String>) -> Unit) -> Unit = { _, status, onRes ->
        onRes(Result.success(status))
    }
) {
    val colors = MaterialTheme.fleetColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var activeStatusTab by rememberSaveable { mutableStateOf("All") }
    var busFilter by rememberSaveable { mutableStateOf(initialBusFilter?.takeIf { it.isNotBlank() } ?: "All") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var conductorFilter by rememberSaveable { mutableStateOf("All") }

    LaunchedEffect(initialBusFilter) {
        if (!initialBusFilter.isNullOrBlank()) {
            busFilter = initialBusFilter
        }
    }

    // Add / Edit Trip Modal State
    var showFormModal by remember { mutableStateOf(false) }
    var editingTrip by remember { mutableStateOf<TripEntity?>(null) }
    var nameInput by rememberSaveable { mutableStateOf("") }
    var typeInput by rememberSaveable { mutableStateOf("Pickup") }
    var busInput by rememberSaveable { mutableStateOf("") }
    var conductorInput by rememberSaveable { mutableStateOf("") }
    var statusInput by rememberSaveable { mutableStateOf("Scheduled") }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }

    val statusCounts = remember(trips) {
        listOf(
            "All" to "All Trips (${trips.size})",
            "Active" to "Active (${trips.count { it.status == "Ongoing" }})",
            "Inactive" to "Inactive (${trips.count { it.status != "Ongoing" }})"
        )
    }

    val busFilterOptions = remember(buses, trips) {
        val distinctBuses = (buses.map { it.busNumber } + trips.map { it.busNumber }).distinct().sorted()
        listOf("All" to "All Buses") + distinctBuses.map { it to it }
    }
    val typeFilterOptions = listOf(
        "All" to "All Types",
        "Pickup" to "Pickup",
        "Drop" to "Drop"
    )
    val conductorFilterOptions = remember(conductors, trips) {
        val distinctCond = (conductors.map { it.fullName } + trips.map { it.conductorName }).distinct().sorted()
        listOf("All" to "All Conductors") + distinctCond.map { it to it }
    }

    val filteredTrips = remember(trips, activeStatusTab, busFilter, typeFilter, conductorFilter) {
        trips.filter { trip ->
            val matchStatus = when (activeStatusTab) {
                "Active" -> trip.status == "Ongoing"
                "Inactive" -> trip.status != "Ongoing"
                else -> true
            }
            val matchBus = busFilter == "All" || trip.busNumber.equals(busFilter, ignoreCase = true)
            val matchType = typeFilter == "All" || trip.tripType.equals(typeFilter, ignoreCase = true)
            val matchCond = conductorFilter == "All" || trip.conductorName.equals(conductorFilter, ignoreCase = true)
            matchStatus && matchBus && matchType && matchCond
        }
    }

    val activeBusConflictForModal = remember(trips, busInput, statusInput, editingTrip) {
        if (statusInput != "Ongoing" || busInput.isBlank()) null
        else trips.firstOrNull {
            it.id != editingTrip?.id &&
                it.busNumber.equals(busInput, ignoreCase = true) &&
                it.status == "Ongoing"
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
                title = "Trip Management",
                subtitle = "${trips.count { it.status == "Ongoing" }} active • ${trips.size} total trips",
                onBackClick = onBackClick,
                backContentDescription = "Back to More"
            ) {
                FleetHeaderActionButton(
                    label = "Add Trip",
                    icon = Icons.Filled.Add,
                    onClick = {
                        editingTrip = null
                        nameInput = ""
                        typeInput = "Pickup"
                        busInput = buses.firstOrNull()?.busNumber
                            ?: trips.firstOrNull()?.busNumber
                            ?: "Bus 04"
                        conductorInput = conductors.firstOrNull { it.status == "Active" }?.fullName
                            ?: conductors.firstOrNull()?.fullName
                            ?: "Suresh Nair"
                        statusInput = "Scheduled"
                        formError = null
                        showFormModal = true
                    },
                    testTag = "add_trip_button"
                )
            }

            // Status Tabs + Dropdown Filters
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        statusCounts.forEach { (tabKey, tabLabel) ->
                            val isSelected = activeStatusTab == tabKey
                            val chipBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                animationSpec = tween(150),
                                label = "tripTabBg"
                            )
                            val chipFg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                animationSpec = tween(150),
                                label = "tripTabFg"
                            )
                            Surface(
                                shape = CircleShape,
                                color = chipBg,
                                contentColor = chipFg,
                                border = if (isSelected) null else BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(CircleShape)
                                    .clickable { activeStatusTab = tabKey }
                                    .testTag("trip_tab_$tabKey")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = tabLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FleetDropdownSelector(
                            label = "",
                            selectedValue = busFilter,
                            displayText = busFilterOptions.find { it.first == busFilter }?.second ?: "All Buses",
                            options = busFilterOptions,
                            onSelect = { busFilter = it },
                            testTag = "trip_filter_bus",
                            modifier = Modifier.weight(1f)
                        )
                        FleetDropdownSelector(
                            label = "",
                            selectedValue = typeFilter,
                            displayText = typeFilterOptions.find { it.first == typeFilter }?.second ?: "All Types",
                            options = typeFilterOptions,
                            onSelect = { typeFilter = it },
                            testTag = "trip_filter_type",
                            modifier = Modifier.weight(1f)
                        )
                        FleetDropdownSelector(
                            label = "",
                            selectedValue = conductorFilter,
                            displayText = conductorFilterOptions.find { it.first == conductorFilter }?.second ?: "All Conductors",
                            options = conductorFilterOptions,
                            onSelect = { conductorFilter = it },
                            testTag = "trip_filter_conductor",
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
                    item(contentType = "banner") {
                        FleetInfoBanner(
                            icon = Icons.Filled.Info,
                            title = "Trip Controls & Scheduling Rule",
                            message = "Start or end live trips here. Ending a trip finalizes its record. Only one trip can run per bus.",
                            testTag = "trips_rule_banner"
                        )
                    }

                    if (filteredTrips.isEmpty()) {
                        item(contentType = "empty") {
                            FleetCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trips_empty_card"),
                                contentPadding = PaddingValues(24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AltRoute,
                                        contentDescription = null,
                                        tint = colors.mutedText,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "No trips match your filters",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (activeStatusTab != "All" || busFilter != "All" || typeFilter != "All" || conductorFilter != "All") {
                                        OutlinedButton(
                                            onClick = {
                                                activeStatusTab = "All"
                                                busFilter = "All"
                                                typeFilter = "All"
                                                conductorFilter = "All"
                                            },
                                            shape = MaterialTheme.shapes.medium,
                                            border = BorderStroke(1.dp, colors.borderStrong),
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 48.dp)
                                                .testTag("trips_clear_filters_button")
                                        ) {
                                            Text("Clear Filters", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredTrips, key = { it.id }, contentType = { "trip_card" }) { trip ->
                            HorizontalTripCard(
                                trip = trip,
                                onCardClick = { onTripClick(trip) },
                                onEditClick = {
                                    editingTrip = trip
                                    nameInput = trip.name
                                    typeInput = trip.tripType
                                    busInput = trip.busNumber
                                    conductorInput = trip.conductorName
                                    statusInput = trip.status
                                    formError = null
                                    showFormModal = true
                                },
                                onToggleActive = {
                                    val nextStatus = if (trip.status == "Ongoing") "Completed" else "Ongoing"
                                    onSetTripStatus(trip, nextStatus) { res ->
                                        scope.launch {
                                            res.onSuccess { updated ->
                                                snackbarHostState.showSnackbar("${trip.name} set to $updated.")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Unable to update trip status.")
                                            }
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

    // Add / Edit Trip Modal
    if (showFormModal) {
        val isEditing = editingTrip != null
        val busOptions = (buses.map { it.busNumber } + trips.map { it.busNumber }).distinct().sorted().map { it to it }
        val condOptions = conductors.map { it.fullName }.distinct().ifEmpty {
            listOf("Suresh Nair", "Ramesh Kumar", "Anil Verma")
        }.map { it to it }
        val statusOptions = listOf(
            "Scheduled" to "Scheduled (Inactive)",
            "Ongoing" to "Ongoing (Active)",
            "Disabled" to "Disabled (Inactive)"
        )

        FleetFormDialog(
            title = if (isEditing) "Edit Trip" else "Add Trip",
            onDismiss = { if (!isProcessing) showFormModal = false },
            footer = {
                OutlinedButton(
                    onClick = { showFormModal = false },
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
                        val target = editingTrip
                        if (target == null) {
                            onAddTrip(
                                nameInput,
                                typeInput,
                                busInput,
                                conductorInput,
                                statusInput,
                            ) { result ->
                                result.onSuccess {
                                    showFormModal = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("${nameInput.trim()} added.")
                                    }
                                }.onFailure { err -> formError = err.message }
                            }
                        } else {
                            onUpdateTrip(
                                target,
                                nameInput,
                                typeInput,
                                busInput,
                                conductorInput,
                                statusInput,
                            ) { result ->
                                result.onSuccess {
                                    showFormModal = false
                                    scope.launch {
                                        snackbarHostState.showSnackbar("${nameInput.trim()} updated.")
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
                        .testTag("trip_modal_save_button")
                ) {
                    Text(
                        text = if (isEditing) "Save Changes" else "Save Trip",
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
                    modifier = Modifier.fillMaxWidth().testTag("trip_modal_error")
                ) {
                    Text(
                        text = formError!!,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (activeBusConflictForModal != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = colors.warningTint,
                    contentColor = colors.onWarningTint,
                    modifier = Modifier.fillMaxWidth().testTag("trip_active_conflict_warning")
                ) {
                    Text(
                        text = "$busInput already has active trip \"${activeBusConflictForModal.name}\". Only one active trip per bus is allowed.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Trip name *",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        formError = null
                    },
                    placeholder = { Text("e.g. Oakridge Afternoon Drop") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trip_modal_name_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FleetDropdownSelector(
                    label = "Type",
                    selectedValue = typeInput,
                    displayText = typeInput,
                    options = listOf("Pickup" to "Pickup", "Drop" to "Drop"),
                    onSelect = { typeInput = it },
                    testTag = "trip_modal_type_dropdown",
                    modifier = Modifier.weight(1f)
                )
                FleetDropdownSelector(
                    label = "Status",
                    selectedValue = statusInput,
                    displayText = statusInput,
                    options = statusOptions,
                    onSelect = {
                        statusInput = it
                        formError = null
                    },
                    testTag = "trip_modal_status_dropdown",
                    modifier = Modifier.weight(1f)
                )
            }

            FleetDropdownSelector(
                label = "Assigned bus",
                selectedValue = busInput,
                displayText = busInput,
                options = busOptions,
                onSelect = {
                    busInput = it
                    formError = null
                },
                testTag = "trip_modal_bus_dropdown"
            )

            FleetDropdownSelector(
                label = "Assigned conductor",
                selectedValue = conductorInput,
                displayText = conductorInput,
                options = condOptions,
                onSelect = { conductorInput = it },
                testTag = "trip_modal_conductor_dropdown"
            )

        }
    }
}

@Composable
private fun HorizontalTripCard(
    trip: TripEntity,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onToggleActive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    val (badgeBg, badgeFg) = statusBadgeColors(trip.status)
    val (typeBg, typeFg) = if (trip.tripType == "Pickup") {
        colors.infoTint to colors.onInfoTint
    } else {
        colors.warningTint to colors.onWarningTint
    }
    val isActive = trip.status == "Ongoing"
    val tripCode = "trp-${trip.displayNumber.toString().padStart(3, '0')}"

    FleetCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("trip_card_${trip.id}"),
        contentPadding = PaddingValues(14.dp),
        onClick = onCardClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top horizontal row: Trip Code + Title + Type & Status Badges + Chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tripCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = colors.mutedText
                        )
                        StatusBadge(
                            label = trip.tripType,
                            containerColor = typeBg,
                            contentColor = typeFg
                        )
                        StatusBadge(
                            label = trip.status,
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                    }
                    Text(
                        text = trip.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "View ${trip.name}",
                    tint = colors.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Middle horizontal info strip: Bus | Conductor | Route | Schedule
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
                            text = "Bus & Schedule",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = "${trip.busNumber} • ${trip.scheduledTime}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Conductor",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = trip.conductorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Horizontal action row: Edit + Activate/Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("trip_edit_button_${trip.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Edit Trip", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onToggleActive,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, if (isActive) colors.warning else colors.success),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isActive) colors.warningTint else colors.successTint,
                        contentColor = if (isActive) colors.onWarningTint else colors.onSuccessTint
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("trip_toggle_active_${trip.id}")
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Filled.Block else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isActive) "End Trip" else "Start Trip",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
