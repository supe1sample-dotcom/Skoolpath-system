package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.TripEntity
import com.example.data.seed.FleetSeedData
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetConfirmDialog
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors

@Composable
fun ViewTripScreen(
    trip: TripEntity?,
    isProcessing: Boolean,
    onBackClick: () -> Unit,
    onEditClick: (TripEntity) -> Unit,
    onViewOnMapClick: (String) -> Unit,
    onViewRecordsClick: (busNumber: String, tripType: String) -> Unit,
    onToggleTripStatus: (TripEntity, onComplete: (String) -> Unit) -> Unit,
    onDeleteTrip: (Long) -> Unit
) {
    val colors = MaterialTheme.fleetColors
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showToggleStatusDialog by remember { mutableStateOf(false) }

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
                title = "View Trip",
                subtitle = "Start/end controlled by Bus App",
                onBackClick = onBackClick,
                backContentDescription = "Back to Trip Management"
            ) {
                if (trip != null) {
                    FleetHeaderActionButton(
                        label = "Edit",
                        icon = Icons.Filled.Edit,
                        onClick = { onEditClick(trip) },
                        testTag = "view_trip_edit_button"
                    )
                }
            }

            if (trip == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                return@Scaffold
            }

        val (badgeBg, badgeFg) = statusBadgeColors(trip.status)
        val recorded = FleetSeedData.routesDirectory.find { it.id == trip.activeRoute }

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
                // Trip Summary Card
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
                                text = trip.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${trip.tripType} Trip",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mutedText
                            )
                        }
                        StatusBadge(
                            label = trip.status,
                            containerColor = badgeBg,
                            contentColor = badgeFg
                        )
                    }
                }

                // Trip Assignment Card
                FleetCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Trip details",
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
                                        text = "Assigned bus",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = trip.busNumber,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Assigned conductor",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = trip.conductorName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Scheduled time",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = trip.scheduledTime,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Cross-app sync",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.mutedText
                                    )
                                    Text(
                                        text = "Trip name changes synchronize with Parent, Bus, and School apps.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                FleetCard(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = if (recorded == null) "Route not recorded" else "Recorded stops (${recorded.stopsCount})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        recorded?.stops?.forEach { stop ->
                            Text("${stop.order}. ${stop.stopName}")
                        }

                        Button(
                            onClick = { onViewOnMapClick(trip.busNumber) },
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("view_trip_map_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Map,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = "View on map", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                // Records, Disable & Delete Actions
                val isTripDisabled = trip.status != "Ongoing"
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onViewRecordsClick(trip.busNumber, trip.tripType) },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, colors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.surfaceCard,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("view_trip_records_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "View records", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = { showToggleStatusDialog = true },
                        enabled = !isProcessing,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (isTripDisabled) colors.success else colors.warning
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isTripDisabled) colors.successTint else colors.warningTint,
                            contentColor = if (isTripDisabled) colors.onSuccessTint else colors.onWarningTint
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("view_trip_toggle_status_button")
                    ) {
                        Icon(
                            imageVector = if (isTripDisabled) Icons.Filled.CheckCircle else Icons.Filled.Block,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isTripDisabled) "Start Trip" else "End Trip",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = { showDeleteDialog = true },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = colors.errorTint,
                            contentColor = colors.onErrorTint
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("view_trip_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Delete Trip", style = MaterialTheme.typography.labelLarge)
                    }
                }
                }
            }
        }
    }

    if (showToggleStatusDialog && trip != null) {
        val willDisable = trip.status == "Ongoing"
        FleetConfirmDialog(
            title = if (willDisable) "End Trip" else "Start Trip",
            message = if (willDisable) {
                "Are you sure you want to end ${trip.name}?"
            } else {
                "Start ${trip.name} now?"
            },
            supportingText = if (willDisable) {
                "Ending this trip finalizes the trip record."
            } else {
                "This starts a live trip for the assigned bus."
            },
            confirmLabel = if (willDisable) "End Trip" else "Start Trip",
            confirmColor = if (willDisable) colors.warning else colors.success,
            confirmContentColor = Color.White,
            isProcessing = isProcessing,
            onDismiss = { showToggleStatusDialog = false },
            onConfirm = {
                showToggleStatusDialog = false
                onToggleTripStatus(trip) { nextStatus ->
                    scope.launch {
                        snackbarHostState.showSnackbar("${trip.name} is now $nextStatus.")
                    }
                }
            }
        )
    }

    if (showDeleteDialog && trip != null) {
        FleetConfirmDialog(
            title = "Delete Trip",
            message = "Are you sure you want to delete ${trip.name}?",
            supportingText = "This removes the scheduled trip from the fleet schedule.",
            confirmLabel = "Delete Trip",
            isProcessing = isProcessing,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDeleteTrip(trip.id)
            }
        )
    }
}
