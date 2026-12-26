package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetTopHeader
import com.example.ui.theme.fleetColors

@Composable
fun MoreScreen(
    unreadAlertsCount: Int,
    onOpenBusManagement: () -> Unit,
    onOpenTripManagement: () -> Unit,
    onOpenConductorManagement: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenSettings: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = MaterialTheme.fleetColors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "More",
            subtitle = "Fleet management & alerts",
            leadingIcon = Icons.Filled.Menu
        )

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
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MoreOptionCard(
                    icon = Icons.Filled.DirectionsBus,
                    iconBg = colors.infoTint,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Bus Management",
                    subtitle = "Registered buses & trips",
                    onClick = onOpenBusManagement,
                    testTag = "more_bus_management"
                )
                MoreOptionCard(
                    icon = Icons.Filled.AltRoute,
                    iconBg = colors.infoTint,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Trip Management",
                    subtitle = "Scheduled, active & past trips",
                    onClick = onOpenTripManagement,
                    testTag = "more_trip_management"
                )
                MoreOptionCard(
                    icon = Icons.Filled.Badge,
                    iconBg = colors.infoTint,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Conductor Management",
                    subtitle = "Accounts, passwords & assignments",
                    onClick = onOpenConductorManagement,
                    testTag = "more_conductor_management"
                )
                MoreOptionCard(
                    icon = Icons.Filled.NotificationsActive,
                    iconBg = colors.errorTint,
                    iconTint = colors.onErrorTint,
                    title = "Alerts",
                    subtitle = "Inactive buses, GPS & trip events",
                    badgeCount = unreadAlertsCount,
                    onClick = onOpenAlerts,
                    testTag = "more_alerts"
                )
                MoreOptionCard(
                    icon = Icons.Filled.Settings,
                    iconBg = colors.neutralTint,
                    iconTint = colors.onNeutralTint,
                    title = "Settings",
                    subtitle = "Appearance & notification preferences",
                    onClick = onOpenSettings,
                    testTag = "more_settings"
                )

                Spacer(modifier = Modifier.size(8.dp))

                OutlinedButton(
                    onClick = onSignOut,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, colors.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colors.surfaceCard,
                        contentColor = colors.onErrorTint
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("more_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Sign out", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun MoreOptionCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    badgeCount: Int = 0,
    onClick: () -> Unit,
    testTag: String
) {
    val colors = MaterialTheme.fleetColors
    FleetCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .testTag(testTag),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                Column(modifier = Modifier.weight(1f)) {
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = badgeCount.toString(),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Open $title",
                    tint = colors.mutedText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
