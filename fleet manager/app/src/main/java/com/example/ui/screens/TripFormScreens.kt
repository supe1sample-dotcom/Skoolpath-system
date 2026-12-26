package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BusEntity
import com.example.data.local.ConductorEntity
import com.example.data.local.TripEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.theme.fleetColors

@Composable
fun AddTripScreen(
    buses: List<BusEntity>,
    conductors: List<ConductorEntity>,
    existingTrips: List<TripEntity>,
    presetBus: String?,
    isProcessing: Boolean,
    onCancel: () -> Unit,
    onSaveTrip: (
        name: String,
        tripType: String,
        busNumber: String,
        conductorName: String,
        onResult: (Result<Long>) -> Unit
    ) -> Unit
) {
    val activeConductors = remember(conductors) {
        conductors.filter { it.status == "Active" }.ifEmpty { conductors }
    }
    val defaultBus = remember(buses, presetBus) {
        if (!presetBus.isNullOrBlank() && buses.any { it.busNumber == presetBus }) {
            presetBus
        } else {
            buses.firstOrNull()?.busNumber.orEmpty()
        }
    }
    val defaultCond = remember(activeConductors) {
        activeConductors.firstOrNull()?.fullName.orEmpty()
    }

    var tripName by rememberSaveable { mutableStateOf("") }
    var tripType by rememberSaveable { mutableStateOf("Pickup") }
    var selectedBus by rememberSaveable { mutableStateOf(defaultBus) }
    var selectedConductor by rememberSaveable { mutableStateOf(defaultCond) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(defaultBus, defaultCond) {
        if (selectedBus.isBlank() && defaultBus.isNotBlank()) selectedBus = defaultBus
        if (selectedConductor.isBlank() && defaultCond.isNotBlank()) selectedConductor = defaultCond
    }

    TripFormBody(
        title = "Add Trip",
        subtitle = "Assign bus and conductor",
        helperText = "Trip name synchronizes with Parent, Bus, and School apps.",
        submitLabel = "Save Trip",
        buses = buses,
        conductors = activeConductors,
        existingTrips = existingTrips,
        editingTripId = null,
        tripName = tripName,
        onTripNameChange = {
            tripName = it
            errorMessage = null
        },
        tripType = tripType,
        onTripTypeChange = { tripType = it },
        selectedBus = selectedBus,
        onSelectedBusChange = { selectedBus = it },
        selectedConductor = selectedConductor,
        onSelectedConductorChange = { selectedConductor = it },
        errorMessage = errorMessage,
        isProcessing = isProcessing,
        onCancel = onCancel,
        onSubmit = {
            onSaveTrip(tripName, tripType, selectedBus, selectedConductor) { result ->
                result.onFailure { err -> errorMessage = err.message }
            }
        }
    )
}

@Composable
fun EditTripScreen(
    trip: TripEntity?,
    buses: List<BusEntity>,
    conductors: List<ConductorEntity>,
    existingTrips: List<TripEntity>,
    isProcessing: Boolean,
    onCancel: () -> Unit,
    onSaveChanges: (
        trip: TripEntity,
        newName: String,
        newType: String,
        newBus: String,
        newConductor: String,
        onResult: (Result<Unit>) -> Unit
    ) -> Unit
) {
    if (trip == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val activeConductors = remember(conductors, trip) {
        val base = conductors.filter { it.status == "Active" || it.fullName == trip.conductorName }
        base.ifEmpty { conductors }
    }

    var tripName by rememberSaveable(trip.id) { mutableStateOf(trip.name) }
    var tripType by rememberSaveable(trip.id) { mutableStateOf(trip.tripType) }
    var selectedBus by rememberSaveable(trip.id) { mutableStateOf(trip.busNumber) }
    var selectedConductor by rememberSaveable(trip.id) { mutableStateOf(trip.conductorName) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    TripFormBody(
        title = "Edit Trip",
        subtitle = "Update trip assignment",
        helperText = "Changes to the trip name sync across Parent, Bus, and School apps.",
        submitLabel = "Save Changes",
        buses = buses,
        conductors = activeConductors,
        existingTrips = existingTrips,
        editingTripId = trip.id,
        tripName = tripName,
        onTripNameChange = {
            tripName = it
            errorMessage = null
        },
        tripType = tripType,
        onTripTypeChange = { tripType = it },
        selectedBus = selectedBus,
        onSelectedBusChange = { selectedBus = it },
        selectedConductor = selectedConductor,
        onSelectedConductorChange = { selectedConductor = it },
        errorMessage = errorMessage,
        isProcessing = isProcessing,
        onCancel = onCancel,
        onSubmit = {
            onSaveChanges(trip, tripName, tripType, selectedBus, selectedConductor) { result ->
                result.onFailure { err -> errorMessage = err.message }
            }
        }
    )
}

@Composable
private fun TripFormBody(
    title: String,
    subtitle: String,
    helperText: String,
    submitLabel: String,
    buses: List<BusEntity>,
    conductors: List<ConductorEntity>,
    existingTrips: List<TripEntity>,
    editingTripId: Long?,
    tripName: String,
    onTripNameChange: (String) -> Unit,
    tripType: String,
    onTripTypeChange: (String) -> Unit,
    selectedBus: String,
    onSelectedBusChange: (String) -> Unit,
    selectedConductor: String,
    onSelectedConductorChange: (String) -> Unit,
    errorMessage: String?,
    isProcessing: Boolean,
    onCancel: () -> Unit,
    onSubmit: () -> Unit
) {
    val colors = MaterialTheme.fleetColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        FleetTopHeader(
            title = title,
            subtitle = subtitle,
            onBackClick = onCancel,
            backContentDescription = "Cancel and go back"
        ) {
            FleetHeaderActionButton(
                label = "Cancel",
                onClick = onCancel,
                testTag = "trip_form_cancel_button"
            )
        }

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
                    .padding(16.dp)
            ) {
                FleetCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (!errorMessage.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = colors.errorTint,
                                contentColor = colors.onErrorTint,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        // Trip name
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Trip name *",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedTextField(
                                value = tripName,
                                onValueChange = onTripNameChange,
                                placeholder = { Text("e.g. Oakridge Afternoon Drop") },
                                singleLine = true,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("trip_name_input")
                            )
                            Text(
                                text = helperText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText
                            )
                        }

                        // Trip type
                        FormDropdownField(
                            label = "Trip type",
                            selectedValue = tripType,
                            displayText = tripType,
                            options = listOf("Pickup" to "Pickup", "Drop" to "Drop"),
                            onSelect = onTripTypeChange,
                            testTag = "trip_type_dropdown"
                        )

                        // Bus selection (no availability check)
                        val busOptions = buses.map { bus ->
                            bus.busNumber to bus.busNumber
                        }
                        val busDisplay = busOptions.find { it.first == selectedBus }?.second ?: selectedBus
                        FormDropdownField(
                            label = if (editingTripId == null) "Select bus" else "Assigned bus",
                            selectedValue = selectedBus,
                            displayText = busDisplay,
                            options = busOptions,
                            onSelect = onSelectedBusChange,
                            testTag = "trip_bus_dropdown"
                        )

                        // Conductor selection (no availability check)
                        val condOptions = conductors.map { cond ->
                            cond.fullName to cond.fullName
                        }
                        val condDisplay = condOptions.find { it.first == selectedConductor }?.second ?: selectedConductor
                        FormDropdownField(
                            label = if (editingTripId == null) "Select conductor" else "Assigned conductor",
                            selectedValue = selectedConductor,
                            displayText = condDisplay,
                            options = condOptions,
                            onSelect = onSelectedConductorChange,
                            testTag = "trip_conductor_dropdown"
                        )

                        HorizontalDivider(color = colors.border)

                        Button(
                            onClick = onSubmit,
                            enabled = !isProcessing,
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("trip_form_submit_button")
                        ) {
                            Text(text = submitLabel, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormDropdownField(
    label: String,
    selectedValue: String,
    displayText: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.fleetColors
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Box {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.borderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { expanded = true }
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayText.ifBlank { selectedValue },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = colors.mutedText
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { (value, optionLabel) ->
                    DropdownMenuItem(
                        text = { Text(text = optionLabel, style = MaterialTheme.typography.bodyMedium) },
                        onClick = {
                            onSelect(value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
