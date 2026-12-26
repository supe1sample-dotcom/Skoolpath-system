package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LocationDisabled
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ConductorUiState
import com.example.ui.components.ActiveTripOfflineWarningBanner
import com.example.ui.components.ConnectivityPill
import com.example.ui.theme.SkoolColors

@Composable
fun OfflineSyncScreen(
    state: ConductorUiState,
    onToggleConnectivity: () -> Unit,
    onReview:(String)->Unit,
    onSynchronizeNow: () -> Unit
) {
    val pendingCount = state.pendingSyncCount
    val activeTrip = state.activeRunningTrip
    val gpsState = when {
        activeTrip == null && state.prefs.gpsStatusLabel == "Updating" -> "Idle"
        else -> state.prefs.gpsStatusLabel
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        // Header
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connectivity & Sync",
                            style = MaterialTheme.typography.headlineMedium,
                            color = SkoolColors.OnSurface
                        )
                        Text(
                            text = "Network, GPS · $pendingCount pending",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkoolColors.OnSurfaceSubtle
                        )
                    }
                    ConnectivityPill(
                        isOnline = state.isOnline,
                        onClick = onToggleConnectivity
                    )
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }
        }

        if (!state.isOnline && activeTrip != null) {
            ActiveTripOfflineWarningBanner(
                title = "Internet lost during active trip",
                subtitle = "Attendance actions continue working and are saved locally with exact timestamps."
            )
        }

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
                // 1. Internet Availability
                SystemHealthCard(
                    title = "School server",
                    description = if (state.isOnline) "Authenticated server contact" else "Attempting reconnection automatically",
                    badgeText = if (state.isOnline) "Online" else "Offline",
                    icon = if (state.isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                    iconTint = if (state.isOnline) SkoolColors.Success else SkoolColors.Error,
                    iconBg = if (state.isOnline) SkoolColors.SuccessTint else SkoolColors.ErrorTint,
                    badgeBg = if (state.isOnline) SkoolColors.SuccessTint else SkoolColors.ErrorTint,
                    badgeFg = if (state.isOnline) SkoolColors.OnSuccessTint else SkoolColors.OnErrorTint
                )

                // 2. GPS Availability
                val gpsUpdating = gpsState == "Updating"
                val gpsDesc = if (state.prefs.lastLatitude != null && state.prefs.lastLongitude != null) {
                    "Last fix ${state.prefs.lastGpsTime} (${String.format("%.4f, %.4f", state.prefs.lastLatitude, state.prefs.lastLongitude)})"
                } else {
                    "Last fix ${state.prefs.lastGpsTime}"
                }
                SystemHealthCard(
                    title = "GPS location service",
                    description = gpsDesc,
                    badgeText = gpsState,
                    icon = if (gpsUpdating) Icons.Filled.MyLocation else Icons.Filled.LocationDisabled,
                    iconTint = if (gpsUpdating) SkoolColors.Success else SkoolColors.Warning,
                    iconBg = if (gpsUpdating) SkoolColors.SuccessTint else SkoolColors.WarningTint,
                    badgeBg = if (gpsUpdating) SkoolColors.SuccessTint else SkoolColors.WarningTint,
                    badgeFg = if (gpsUpdating) SkoolColors.OnSuccessTint else SkoolColors.OnWarningTint
                )

                // 3. Pending Attendance Sync
                val hasPending = pendingCount > 0
                SystemHealthCard(
                    title = "Trip event queue",
                    description = state.syncEvents.firstOrNull { it.action.startsWith("Review:") }?.action ?: "$pendingCount ${if (pendingCount == 1) "event" else "events"} waiting",
                    badgeText = if (hasPending) "$pendingCount Pending" else "All Synced",
                    icon = if (hasPending) Icons.Filled.SyncProblem else Icons.Filled.CloudDone,
                    iconTint = if (hasPending) SkoolColors.Warning else SkoolColors.Success,
                    iconBg = if (hasPending) SkoolColors.WarningTint else SkoolColors.SuccessTint,
                    badgeBg = if (hasPending) SkoolColors.WarningTint else SkoolColors.SuccessTint,
                    badgeFg = if (hasPending) SkoolColors.OnWarningTint else SkoolColors.OnSuccessTint
                )

                if (!state.statusMessage.isNullOrEmpty()) {
                    Surface(
                        color = SkoolColors.ErrorTint,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = state.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = SkoolColors.OnErrorTint,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                val rejected=state.syncEvents.firstOrNull{it.action.startsWith("Review:")}
                if(rejected!=null) {
                    val confirming = androidx.compose.runtime.remember(rejected.id){androidx.compose.runtime.mutableStateOf(false)}
                    androidx.compose.material3.TextButton(onClick={confirming.value=true}){
                        Text("Review rejected event · "+rejected.studentName.ifBlank{"Location"})
                    }
                    if(confirming.value)androidx.compose.material3.AlertDialog(
                        onDismissRequest={confirming.value=false},
                        title={Text("Use current server state?")},
                        text={Text(rejected.action+"\nArchive this rejected event and dependent edits locally. They will remain unsynchronized. Review the server record before marking again.")},
                        confirmButton={androidx.compose.material3.TextButton(onClick={confirming.value=false;onReview(rejected.id)}){Text("Archive and refresh")}},
                        dismissButton={androidx.compose.material3.TextButton(onClick={confirming.value=false}){Text("Keep pending")}}
                    )
                }
                // Sync Action Button
                val buttonLabel = when {
                    !state.isOnline -> "Retry connection & sync"
                    pendingCount > 0 -> "Synchronize $pendingCount pending ${if (pendingCount == 1) "event" else "events"}"
                    else -> "Everything is up to date"
                }

                Button(
                    onClick = onSynchronizeNow,
                    enabled = !state.isProcessing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SkoolColors.Primary,
                        contentColor = SkoolColors.OnPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("sync_now_button")
                ) {
                    if (state.isProcessing) {
                        CircularProgressIndicator(
                            color = SkoolColors.OnPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = buttonLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SystemHealthCard(
    title: String,
    description: String,
    badgeText: String,
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    badgeBg: Color,
    badgeFg: Color
) {
    Surface(
        color = SkoolColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SkoolColors.Border),
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = iconBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = SkoolColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = SkoolColors.OnSurfaceSubtle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                color = badgeBg,
                contentColor = badgeFg,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
