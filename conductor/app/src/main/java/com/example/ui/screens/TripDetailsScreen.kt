package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.RoutePathEntity
import com.example.ui.ConductorUiState
import com.example.ui.components.ActiveTripOfflineWarningBanner
import com.example.ui.components.BackIconBox
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.TripStatusBadge
import com.example.ui.theme.SkoolColors

@Composable
fun TripDetailsScreen(
    state: ConductorUiState,
    onBack: () -> Unit,
    onToggleConnectivity: () -> Unit,
    onSelectTrip: (String) -> Unit,
    onOpenAttendance: () -> Unit,
    onStartTrip: (String) -> Unit,
    onEndTrip: (String, () -> Unit) -> Unit,
    onSelectRoutePath: (String, String) -> Unit,
    onAddRoutePath: (String, String, String, String) -> Unit,
    onLocationPermissionResult: () -> Unit,
    onAfterTripEndedNavigateHome: () -> Unit
) {
    val trip = state.selectedTrip ?: state.trips.firstOrNull()
    val otherRunning = trip?.let { current ->
        state.trips.firstOrNull { it.status == "Running" && it.id != current.id }
    }
    val hasActiveTrip = state.activeRunningTrip != null

    var showStartDialog by remember { mutableStateOf(false) }
    var showEndDialog by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onLocationPermissionResult()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        // Contextual Header
        Surface(
            color = SkoolColors.Surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        BackIconBox(
                            contentDescription = "Back to Home Dashboard",
                            onClick = onBack
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = trip?.name ?: "Trip Details",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SkoolColors.OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = trip?.busNumber.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SkoolColors.OnSurfaceSubtle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    ConnectivityPill(
                        isOnline = state.isOnline,
                        onClick = onToggleConnectivity
                    )
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }
        }

        if (!state.isOnline && hasActiveTrip) {
            ActiveTripOfflineWarningBanner(
                title = "Internet disconnected during active trip",
                subtitle = "Trip and attendance actions are saved locally and will sync when connection returns."
            )
        }

        if (trip == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "No trips assigned to this bus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkoolColors.OnSurfaceSubtle
                )
            }
            return
        }

        val tripAtt = state.attendanceByTrip[trip.id].orEmpty()
        val totalStudents = tripAtt.size
        val primaryTarget = if (trip.type == "Pickup") "Boarded" else "Deboarded"
        val primaryCount = tripAtt.values.count { it.status == primaryTarget }
        val absentCount = tripAtt.values.count { it.status == "Absent" }
        val processedCount = primaryCount + absentCount
        val pendingCount = (totalStudents - processedCount).coerceAtLeast(0)
        val progress = if (totalStudents > 0) processedCount.toFloat() / totalStudents else 0f

        val canStart = trip.status != "Running" && otherRunning == null && !state.isProcessing
        val canEnd = trip.status == "Running" && !state.isProcessing


        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                // Daily Trips Switcher
                if (state.trips.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(state.trips, key = { it.id }) { t ->
                            val isSelected = t.id == trip.id
                            val dotColor = when (t.status) {
                                "Running" -> if (isSelected) SkoolColors.OnPrimary else SkoolColors.Success
                                "Completed" -> if (isSelected) SkoolColors.OnPrimary else SkoolColors.Secondary
                                else -> if (isSelected) SkoolColors.OnPrimary.copy(alpha = 0.8f) else SkoolColors.OnSurfaceSubtle
                            }
                            Surface(
                                onClick = { onSelectTrip(t.id) },
                                color = if (isSelected) SkoolColors.Primary else SkoolColors.Surface,
                                contentColor = if (isSelected) SkoolColors.OnPrimary else SkoolColors.OnSurface,
                                shape = RoundedCornerShape(999.dp),
                                border = if (isSelected) null else BorderStroke(1.dp, SkoolColors.Border),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("trip_switch_${t.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = t.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Trip Summary Card
                Surface(
                    color = SkoolColors.Surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SkoolColors.Border),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = SkoolColors.InfoTint,
                                contentColor = SkoolColors.OnInfoTint,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (trip.type == "Pickup") "Boarding" else "Deboarding",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                            TripStatusBadge(status = trip.status)
                        }

                        HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Assigned bus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = trip.busNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkoolColors.OnSurface
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Registration",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = state.prefs.busRegistration,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkoolColors.OnSurface
                                )
                            }
                        }

                        HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)

                        LinearProgressIndicator(
                            progress = { progress },
                            color = SkoolColors.Primary,
                            trackColor = SkoolColors.SurfaceSubtle,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SkoolColors.SurfaceSubtle)
                                .padding(vertical = 10.dp)
                        ) {
                            TripDetailStatCell(
                                value = primaryCount.toString(),
                                label = primaryTarget,
                                valueColor = SkoolColors.Success,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(32.dp)
                                    .background(SkoolColors.Border)
                            )
                            TripDetailStatCell(
                                value = pendingCount.toString(),
                                label = "Pending",
                                valueColor = SkoolColors.OnSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(32.dp)
                                    .background(SkoolColors.Border)
                            )
                            TripDetailStatCell(
                                value = absentCount.toString(),
                                label = "Absent",
                                valueColor = SkoolColors.OnErrorTint,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // One-Active-Trip Enforcement Notice
                if (otherRunning != null) {
                    Surface(
                        color = SkoolColors.WarningTint,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("one_active_trip_notice")
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = SkoolColors.OnWarningTint,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(20.dp)
                            )
                            Text(
                                text = "\"${otherRunning.name}\" is currently Running on ${trip.busNumber}. End it before starting another trip.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkoolColors.OnWarningTint
                            )
                        }
                    }
                }

                val recorded = RouteActions(trip, !hasActiveTrip && !state.isProcessing)
                if (recorded || trip.status == "Running") {
                // Primary Actions
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = onOpenAttendance,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkoolColors.Primary,
                            contentColor = SkoolColors.OnPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("open_student_attendance_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.HowToReg,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Open student attendance",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { showStartDialog = true },
                            enabled = canStart,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkoolColors.Primary,
                                contentColor = SkoolColors.OnPrimary,
                                disabledContainerColor = SkoolColors.Disabled,
                                disabledContentColor = SkoolColors.OnDisabled
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("start_trip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Start trip", style = MaterialTheme.typography.labelLarge)
                        }

                        Button(
                            onClick = {
                                if (state.prefs.confirmEndTrip) {
                                    showEndDialog = true
                                } else {
                                    onEndTrip(trip.id, onAfterTripEndedNavigateHome)
                                }
                            },
                            enabled = canEnd,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkoolColors.Error,
                                contentColor = SkoolColors.OnError,
                                disabledContainerColor = SkoolColors.Disabled,
                                disabledContentColor = SkoolColors.OnDisabled
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("end_trip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("End trip", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                }
            }
        }
    }

    if (showStartDialog && trip != null) {
        StartTripConfirmDialog(
            tripTitle = "${trip.name} · ${trip.busNumber}",
            busNumber = trip.busNumber,
            onDismiss = { showStartDialog = false },
            onConfirm = {
                showStartDialog = false
                val permissions=mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)
                if(android.os.Build.VERSION.SDK_INT>=33)permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                locationPermissionLauncher.launch(permissions.toTypedArray())
                onStartTrip(trip.id)
            }
        )
    }

    if (showEndDialog && trip != null) {
        val tripAtt = state.attendanceByTrip[trip.id].orEmpty()
        val total = state.students.size
        val target = if (trip.type == "Pickup") "Boarded" else "Deboarded"
        val processed = tripAtt.values.count { it.status == target || it.status == "Absent" }
        val pending = (total - processed).coerceAtLeast(0)

        EndTripConfirmDialog(
            tripTitle = "${trip.name} · ${trip.busNumber}",
            busNumber = trip.busNumber,
            pendingCount = if (state.prefs.pendingReminder) pending else 0,
            onDismiss = { showEndDialog = false },
            onConfirm = {
                showEndDialog = false
                onEndTrip(trip.id, onAfterTripEndedNavigateHome)
            }
        )
    }

}

@Composable
private fun TripDetailStatCell(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = valueColor)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = SkoolColors.OnSurfaceSubtle)
    }
}

@Composable
private fun StartTripConfirmDialog(
    tripTitle: String,
    busNumber: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SkoolColors.Surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SkoolColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start trip?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = SkoolColors.OnSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close dialog",
                            tint = SkoolColors.OnSurfaceSubtle
                        )
                    }
                }
                Text(
                    text = tripTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = SkoolColors.OnSurface
                )
                Text(
                    text = "Starting this trip will begin live GPS location tracking and change $busNumber status to Online.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkoolColors.OnSurfaceSubtle
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkoolColors.Primary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkoolColors.Primary,
                            contentColor = SkoolColors.OnPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_start_trip_button")
                    ) {
                        Text("Start trip", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun EndTripConfirmDialog(
    tripTitle: String,
    busNumber: String,
    pendingCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = SkoolColors.Surface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, SkoolColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Text(
                    text = "End active trip?",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SkoolColors.OnSurface
                )
                Text(
                    text = tripTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = SkoolColors.OnSurface
                )
                Text(
                    text = "Ending this trip will stop GPS location collection and change $busNumber status to Offline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SkoolColors.OnSurfaceSubtle
                )
                if (pendingCount > 0) {
                    Surface(
                        color = SkoolColors.WarningTint,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "$pendingCount ${if (pendingCount == 1) "student is" else "students are"} still marked Pending.",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnWarningTint,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = SkoolColors.Primary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SkoolColors.Error,
                            contentColor = SkoolColors.OnError
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("confirm_end_trip_button")
                    ) {
                        Text("End trip", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
