package com.example.ui.screens
import com.example.*

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TripEntity
import com.example.data.seed.FleetSeedData
import com.example.data.seed.RouteDirectoryEntry
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetDropdownSelector
import com.example.ui.components.FleetFormDialog
import com.example.ui.components.FleetInfoBanner
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.fleetColors

@Composable
fun RoutesDirectoryScreen(
    trips: List<TripEntity>,
    initialBusFilter: String? = null,
    onBackClick: () -> Unit,
    onOpenLiveTracking: (busNumber: String) -> Unit
) {
    val colors = MaterialTheme.fleetColors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var busFilter by rememberSaveable { mutableStateOf(initialBusFilter?.takeIf { it.isNotBlank() } ?: "All") }
    var selectedRouteForModal by remember { mutableStateOf<RouteDirectoryEntry?>(null) }

    LaunchedEffect(initialBusFilter) {
        if (!initialBusFilter.isNullOrBlank()) {
            busFilter = initialBusFilter
        }
    }

    val routes = FleetSeedData.routesDirectory
    val busOptions = remember(routes) {
        listOf("All" to "All Buses") + routes.map { it.busNumber }.distinct().sorted().map { it to it }
    }

    val filteredRoutes = remember(routes, searchQuery, typeFilter, busFilter) {
        val q = searchQuery.trim()
        routes.filter { route ->
            val matchType = typeFilter == "All" || route.tripType.equals(typeFilter, ignoreCase = true)
            val matchBus = busFilter == "All" || route.busNumber.equals(busFilter, ignoreCase = true)
            val matchQuery = q.isEmpty() ||
                route.routeName.contains(q, ignoreCase = true) ||
                route.busNumber.contains(q, ignoreCase = true) ||
                route.displayCode.contains(q, ignoreCase = true) ||
                route.id.contains(q, ignoreCase = true) ||
                route.stops.any { it.stopName.contains(q, ignoreCase = true) }
            matchType && matchBus && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "Routes Directory",
            subtitle = "${routes.size} configured school routes",
            onBackClick = onBackClick,
            backContentDescription = "Back to More"
        ) {
            Surface(
                shape = CircleShape,
                color = colors.infoTint,
                contentColor = colors.onInfoTint,
                modifier = Modifier.testTag("routes_readonly_indicator")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Read-Only View",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        // Search & Filter Bar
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
                    placeholder = { Text("Search route, bus, ID, or stop name...") },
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
                        .testTag("routes_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1.4f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Pickup", "Drop").forEach { option ->
                            val isSelected = typeFilter == option
                            val chipBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                animationSpec = tween(150),
                                label = "routeTypeBg"
                            )
                            val chipFg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                animationSpec = tween(150),
                                label = "routeTypeFg"
                            )
                            Surface(
                                shape = CircleShape,
                                color = chipBg,
                                contentColor = chipFg,
                                border = if (isSelected) null else BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(CircleShape)
                                    .clickable { typeFilter = option }
                                    .testTag("routes_filter_type_$option")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (option == "All") "All Types" else option,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }
                    }

                    FleetDropdownSelector(
                        label = "",
                        selectedValue = busFilter,
                        displayText = busOptions.find { it.first == busFilter }?.second ?: "All Buses",
                        options = busOptions,
                        onSelect = { busFilter = it },
                        testTag = "routes_filter_bus",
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
                        icon = Icons.Filled.Lock,
                        title = "Read-Only Directory",
                        message = "Corridors and stop sequences are maintained centrally by School Administration. Select any route to inspect stops or open Live Tracking.",
                        testTag = "routes_readonly_banner"
                    )
                }

                if (filteredRoutes.isEmpty()) {
                    item(contentType = "empty") {
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("routes_empty_card"),
                            contentPadding = PaddingValues(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Route,
                                    contentDescription = null,
                                    tint = colors.mutedText,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No matching routes found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                OutlinedButton(
                                    onClick = {
                                        searchQuery = ""
                                        typeFilter = "All"
                                        busFilter = "All"
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, colors.borderStrong),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("routes_clear_filters_button")
                                ) {
                                    Text("Clear Filters", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                } else {
                    items(filteredRoutes, key = { it.id }, contentType = { "route_card" }) { route ->
                        val assignedTripCount = trips.count {
                            it.activeRoute.equals(route.routeName, ignoreCase = true) ||
                                it.busNumber.equals(route.busNumber, ignoreCase = true)
                        }
                        HorizontalRouteCard(
                            route = route,
                            assignedTripsCount = assignedTripCount,
                            onViewStops = { selectedRouteForModal = route },
                            onOpenLiveTracking = { onOpenLiveTracking(route.busNumber) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    // Read-Only Route Map & Stop Sequence Modal
    selectedRouteForModal?.let { route ->
        FleetFormDialog(
            title = "${route.routeName} (${route.displayCode})",
            onDismiss = { selectedRouteForModal = null },
            footer = {
                OutlinedButton(
                    onClick = { selectedRouteForModal = null },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, colors.borderStrong),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val targetBus = route.busNumber
                        selectedRouteForModal = null
                        onOpenLiveTracking(targetBus)
                    },
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("route_modal_live_tracking_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Open Live Tracking", style = MaterialTheme.typography.labelLarge)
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
                    text = "${route.busNumber} • ${route.tripType} • ${route.stopsCount} stops (${route.estimatedDuration})",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Read-Only Route Path Map Preview
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = colors.mapBackground,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .testTag("route_modal_map_preview")
            ) {
                RoadMap(route.routeMap,Modifier.fillMaxSize())
            }

            Text(
                text = "Stop sequence (${route.stops.size} stops)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            route.stops.forEach { stop ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, colors.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.infoTint,
                            contentColor = colors.onInfoTint,
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = stop.order.toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stop.stopName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stop.scheduledTime,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalRouteCard(
    route: RouteDirectoryEntry,
    assignedTripsCount: Int,
    onViewStops: () -> Unit,
    onOpenLiveTracking: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.fleetColors
    val (typeBg, typeFg) = if (route.tripType == "Pickup") {
        colors.infoTint to colors.onInfoTint
    } else {
        colors.warningTint to colors.onWarningTint
    }

    FleetCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("route_card_${route.id}"),
        contentPadding = PaddingValues(14.dp),
        onClick = onViewStops
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = route.displayCode,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = colors.mutedText
                        )
                        StatusBadge(
                            label = route.tripType,
                            containerColor = typeBg,
                            contentColor = typeFg
                        )
                        StatusBadge(
                            label = route.busNumber,
                            containerColor = colors.neutralTint,
                            contentColor = colors.onNeutralTint
                        )
                    }
                    Text(
                        text = route.routeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Horizontal Metrics Row: Assigned Trips | Stops
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Assigned trips",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = "$assignedTripsCount",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Stops",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = "${route.stopsCount} stops",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Horizontal Read-Only Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewStops,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, colors.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("route_view_stops_${route.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Map & Stops", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = onOpenLiveTracking,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .testTag("route_live_tracking_${route.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Live Tracking", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
