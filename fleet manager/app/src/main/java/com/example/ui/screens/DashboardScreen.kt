package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertEntity
import com.example.data.local.BusEntity
import com.example.data.local.SessionState
import com.example.data.local.TripEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors

@Composable
fun DashboardScreen(
    session: SessionState,
    buses: List<BusEntity>,
    trips: List<TripEntity>,
    alerts: List<AlertEntity>,
    onToggleOffline: () -> Unit,
    onRetrySync: () -> Unit,
    onViewAllAlerts: () -> Unit,
    onAlertClick: (AlertEntity) -> Unit,
    onOpenBusManagement: () -> Unit,
    onOpenTripManagement: () -> Unit,
    onTripClick: (TripEntity) -> Unit = {}
) {
    val colors = MaterialTheme.fleetColors
    val activeBusesCount = buses.count { it.status == "Online" }
    val offlineBusesCount = buses.count { it.status == "Offline" }
    val ongoingTrips = trips.filter { it.status == "Ongoing" }
    val activeTripsCount = ongoingTrips.size
    val latestAlerts = alerts.take(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "Dashboard",
            subtitle = listOf(session.schoolName, session.username, session.managerCode).filter { it.isNotBlank() }.joinToString(" • "),
            leadingIcon = Icons.Filled.DirectionsBus
        ) {
            val unreadCount = alerts.count { !it.isRead }
            Box {
                IconButton(
                    onClick = onViewAllAlerts,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_header_alerts_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = if (unreadCount > 0) {
                            "Alerts, $unreadCount unread"
                        } else {
                            "Open Alerts"
                        },
                        tint = colors.onHeaderContainer
                    )
                }
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = 10.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.error)
                    )
                }
            }
            FleetHeaderActionButton(
                label = if (session.isOfflineMode) "Offline" else "Refresh",
                icon = if (session.isOfflineMode) Icons.Filled.WifiOff else Icons.Filled.CloudDone,
                onClick = onToggleOffline,
                testTag = "dashboard_sync_toggle"
            )
        }

        AnimatedVisibility(visible = session.isOfflineMode) {
            Surface(
                color = colors.warningTint,
                contentColor = colors.onWarningTint,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_offline_banner")
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WifiOff,
                                contentDescription = "Offline",
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Offline mode. Showing last cached data.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = onRetrySync,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_retry_sync")
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onWarningTint,
                                textDecoration = TextDecoration.Underline
                            )
                        }
                    }
                    HorizontalDivider(color = colors.warning.copy(alpha = 0.3f))
                }
            }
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Fleet Overview: 3 Summary Cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Fleet overview",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryStatCard(
                            icon = Icons.Filled.DirectionsBus,
                            iconBg = colors.successTint,
                            iconTint = colors.onSuccessTint,
                            value = "$activeBusesCount/${buses.size}",
                            label = "Active Buses",
                            onClick = onOpenBusManagement,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("dashboard_stat_active_buses")
                        )
                        SummaryStatCard(
                            icon = Icons.Filled.SignalWifiOff,
                            iconBg = colors.errorTint,
                            iconTint = colors.onErrorTint,
                            value = offlineBusesCount.toString(),
                            label = "Offline Buses",
                            onClick = onOpenBusManagement,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("dashboard_stat_offline_buses")
                        )
                        SummaryStatCard(
                            icon = Icons.Filled.Route,
                            iconBg = colors.infoTint,
                            iconTint = colors.onInfoTint,
                            value = activeTripsCount.toString(),
                            label = "Active Trips",
                            onClick = onOpenTripManagement,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("dashboard_stat_active_trips")
                        )
                    }
                }

                // Ongoing Trips Live Overview
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ongoing trips",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onOpenTripManagement,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_view_all_trips")
                        ) {
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    FleetCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_ongoing_trips_card"),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (ongoingTrips.isEmpty()) {
                            Text(
                                text = "No ongoing trips right now.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            ongoingTrips.take(3).forEachIndexed { index, trip ->
                                val (tBg, tFg) = statusBadgeColors(trip.status)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onTripClick(trip) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("dashboard_ongoing_trip_${trip.id}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = trip.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusBadge(
                                                label = trip.tripType,
                                                containerColor = tBg,
                                                contentColor = tFg
                                            )
                                        }
                                        Text(
                                            text = "${trip.busNumber} • ${trip.conductorName}",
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
                                        Text(
                                            text = trip.scheduledTime,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = colors.mutedText
                                        )
                                        Icon(
                                            imageVector = Icons.Filled.ChevronRight,
                                            contentDescription = "Open ${trip.name}",
                                            tint = colors.mutedText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (index < ongoingTrips.take(3).lastIndex) {
                                    HorizontalDivider(color = colors.border)
                                }
                            }
                        }
                    }
                }

                // Latest 3 Alerts
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Latest alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = onViewAllAlerts,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dashboard_view_all_alerts")
                        ) {
                            Text(
                                text = "View All",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = Icons.Filled.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    FleetCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        if (latestAlerts.isEmpty()) {
                            Text(
                                text = "No recent alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            latestAlerts.forEachIndexed { index, alert ->
                                val (badgeBg, badgeFg) = statusBadgeColors(alert.priority)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onAlertClick(alert) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = alert.type,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            StatusBadge(
                                                label = alert.priority,
                                                containerColor = badgeBg,
                                                contentColor = badgeFg
                                            )
                                        }
                                        Text(
                                            text = "${alert.busNumber} • ${alert.tripName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = alert.timeText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.mutedText
                                    )
                                }
                                if (index < latestAlerts.lastIndex) {
                                    HorizontalDivider(color = colors.border)
                                }
                            }
                        }
                    }
                }

                // Quick Actions: 2 cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick actions",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        QuickActionCard(
                            icon = Icons.Filled.Commute,
                            iconBg = MaterialTheme.colorScheme.primary,
                            iconTint = MaterialTheme.colorScheme.onPrimary,
                            title = "Bus Management",
                            subtitle = "Manage fleet buses",
                            onClick = onOpenBusManagement,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("quick_action_bus_management")
                        )
                        QuickActionCard(
                            icon = Icons.Filled.AltRoute,
                            iconBg = MaterialTheme.colorScheme.secondary,
                            iconTint = MaterialTheme.colorScheme.onSecondary,
                            title = "Trip Management",
                            subtitle = "View buses & trips",
                            onClick = onOpenTripManagement,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("quick_action_trip_management")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    value: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    FleetCard(
        modifier = modifier,
        contentPadding = PaddingValues(12.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = iconBg,
                contentColor = iconTint,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedText
            )
        }
    }
}

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    FleetCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = iconBg,
                contentColor = iconTint,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText
            )
        }
    }
}
