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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TripEntity
import com.example.ui.ConductorUiState
import com.example.ui.components.ConnectivityPill
import com.example.ui.components.HomeSyncWarningBanner
import com.example.ui.components.TripStatusBadge
import com.example.ui.theme.SkoolColors

@Composable
fun HomeDashboardScreen(
    state: ConductorUiState,
    onToggleConnectivity: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenTripDetails: (String) -> Unit,
    onOpenAttendance: (String) -> Unit
) {
    val activeTrip = state.activeRunningTrip
    val totalStudents = activeTrip?.let { state.attendanceByTrip[it.id]?.size } ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        // Compact Refined Header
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
                        Surface(
                            color = SkoolColors.Primary,
                            contentColor = SkoolColors.OnPrimary,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsBus,
                                    contentDescription = "School Bus",
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Text(
                            text = state.prefs.conductorName,
                            style = MaterialTheme.typography.titleMedium,
                            color = SkoolColors.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConnectivityPill(
                            isOnline = state.isOnline,
                            onClick = onToggleConnectivity
                        )
                        Surface(
                            onClick = onOpenSettings,
                            color = SkoolColors.SurfaceSubtle,
                            contentColor = SkoolColors.Primary,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Open settings",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }
        }

        // Offline / Sync Pending Banner
        if (!state.isOnline || state.pendingSyncCount > 0) {
            HomeSyncWarningBanner(
                isOnline = state.isOnline,
                pendingCount = state.pendingSyncCount,
                onViewSync = onOpenSync
            )
        }

        // Scrollable Content
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
            ) {
                // Assigned Bus & Active Trip Hero Card
                item(key = "hero_card") {
                    AssignedBusHeroCard(
                        busNumber = displayBus(state.prefs.busNumber),
                        busRegistration = state.prefs.busRegistration,
                        gpsStatusLabel = state.prefs.gpsStatusLabel,
                        activeTrip = activeTrip,
                        totalStudents = totalStudents,
                        attendanceForActiveTrip = activeTrip?.let { state.attendanceByTrip[it.id] }.orEmpty(),
                        onViewTrip = { activeTrip?.let { onOpenTripDetails(it.id) } },
                        onMarkAttendance = { activeTrip?.let { onOpenAttendance(it.id) } }
                    )
                }

                // Trips Header
                item(key = "trips_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Text(
                            text = "Trips",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SkoolColors.OnSurface
                        )
                        Text(
                            text = "${state.trips.size} assigned",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnSurfaceSubtle
                        )
                    }
                }

                // Assigned Trips List
                items(
                    items = state.trips,
                    key = { it.id }
                ) { trip ->
                    val tripAtt = state.attendanceByTrip[trip.id].orEmpty()
                    val targetAction = if (trip.type == "Pickup") "Boarded" else "Deboarded"
                    val completedCount = tripAtt.values.count { it.status == targetAction }
                    TripDashboardCard(
                        trip = trip,
                        busNumber = displayBus(state.prefs.busNumber),
                        targetAction = targetAction,
                        count = completedCount,
                        total = tripAtt.size,
                        onClick = { onOpenTripDetails(trip.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AssignedBusHeroCard(
    busNumber: String,
    busRegistration: String,
    gpsStatusLabel: String,
    activeTrip: TripEntity?,
    totalStudents: Int,
    attendanceForActiveTrip: Map<String, com.example.data.local.AttendanceEntity>,
    onViewTrip: () -> Unit,
    onMarkAttendance: () -> Unit
) {
    val isUpdatingGps = activeTrip != null && gpsStatusLabel == "Updating"
    val gpsPillBg = when {
        activeTrip == null -> SkoolColors.SurfaceSubtle
        gpsStatusLabel == "Updating" -> SkoolColors.SuccessTint
        else -> SkoolColors.WarningTint
    }
    val gpsPillFg = when {
        activeTrip == null -> SkoolColors.OnSurfaceSubtle
        gpsStatusLabel == "Updating" -> SkoolColors.OnSuccessTint
        else -> SkoolColors.OnWarningTint
    }
    val gpsText = when {
        activeTrip == null -> "GPS idle"
        gpsStatusLabel == "Updating" -> "GPS updating"
        else -> gpsStatusLabel
    }

    Surface(
        color = SkoolColors.HeroContainer,
        contentColor = SkoolColors.OnHeroContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, SkoolColors.Border.copy(alpha = 0.25f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bus_hero_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Assigned bus",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkoolColors.OnHeroContainer.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = busNumber,
                            style = MaterialTheme.typography.displaySmall,
                            color = SkoolColors.OnHeroContainer
                        )
                        Text(
                            text = busRegistration,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SkoolColors.OnHeroContainer.copy(alpha = 0.9f),
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }

                Surface(
                    color = gpsPillBg,
                    contentColor = gpsPillFg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isUpdatingGps) Icons.Filled.MyLocation else Icons.Filled.GpsOff,
                            contentDescription = gpsText,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = gpsText,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }

            if (activeTrip != null) {
                val targetLabel = if (activeTrip.type == "Pickup") "Boarded" else "Deboarded"
                val targetCount = attendanceForActiveTrip.values.count { it.status == targetLabel }
                val absentCount = attendanceForActiveTrip.values.count { it.status == "Absent" }
                val pendingCount = (totalStudents - targetCount - absentCount).coerceAtLeast(0)
                val progress = if (totalStudents > 0) targetCount.toFloat() / totalStudents else 0f

                HorizontalDivider(
                    color = SkoolColors.OnHeroContainer.copy(alpha = 0.2f),
                    thickness = 1.dp
                )

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(SkoolColors.Success)
                            )
                            Text(
                                text = "${activeTrip.name} · Running",
                                style = MaterialTheme.typography.titleMedium,
                                color = SkoolColors.OnHeroContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$targetCount / $totalStudents $targetLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnHeroContainer.copy(alpha = 0.94f)
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        color = SkoolColors.Success,
                        trackColor = SkoolColors.OnHeroContainer.copy(alpha = 0.22f),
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
                            .background(SkoolColors.OnHeroContainer.copy(alpha = 0.12f))
                            .padding(vertical = 8.dp)
                    ) {
                        HeroStatCell(
                            count = targetCount.toString(),
                            label = targetLabel,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(SkoolColors.OnHeroContainer.copy(alpha = 0.22f))
                        )
                        HeroStatCell(
                            count = pendingCount.toString(),
                            label = "Pending",
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(SkoolColors.OnHeroContainer.copy(alpha = 0.22f))
                        )
                        HeroStatCell(
                            count = absentCount.toString(),
                            label = "Absent",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = onViewTrip,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SkoolColors.OnHeroContainer.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = SkoolColors.OnHeroContainer.copy(alpha = 0.16f),
                                contentColor = SkoolColors.OnHeroContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("hero_view_trip_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Route,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "View trip",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1
                            )
                        }

                        Button(
                            onClick = onMarkAttendance,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkoolColors.OnHeroContainer,
                                contentColor = SkoolColors.HeroContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("hero_mark_attendance_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.HowToReg,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Mark attendance",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatCell(
    count: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.titleMedium,
            color = SkoolColors.OnHeroContainer,
            textAlign = TextAlign.Center
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SkoolColors.OnHeroContainer.copy(alpha = 0.9f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun TripDashboardCard(
    trip: TripEntity,
    busNumber: String,
    targetAction: String,
    count: Int,
    total: Int,
    onClick: () -> Unit
) {
    val isRunning = trip.status == "Running"
    val borderStroke = if (isRunning) {
        BorderStroke(2.dp, SkoolColors.Primary)
    } else {
        BorderStroke(1.dp, SkoolColors.Border)
    }
    val typeLabel = if (trip.type == "Pickup") "Boarding" else "Deboarding"

    Surface(
        onClick = onClick,
        color = SkoolColors.Surface,
        contentColor = SkoolColors.OnSurface,
        shape = RoundedCornerShape(16.dp),
        border = borderStroke,
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trip_card_${trip.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trip.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = SkoolColors.OnSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$typeLabel · $busNumber",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkoolColors.OnSurfaceSubtle
                    )
                }
                TripStatusBadge(status = trip.status)
            }

            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "$targetAction students",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkoolColors.OnSurfaceSubtle
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$count / $total",
                        style = MaterialTheme.typography.titleMedium,
                        color = SkoolColors.OnSurface
                    )
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = SkoolColors.OnSurfaceSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
