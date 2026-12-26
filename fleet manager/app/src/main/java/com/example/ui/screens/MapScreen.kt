package com.example.ui.screens
import com.example.*

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.LocationSearching
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.data.local.BusEntity
import com.example.data.seed.FleetSeedData
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetHeaderActionButton
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MapScreen(
    buses: List<BusEntity>,
    initialBusNum: String? = null,
    lastSyncText: String = "--",
    onRefreshLocations: (timestamp: String) -> Unit = {},
    onStepSimulatedTelemetry: (timestamp: String) -> Unit = {}
) {
    val colors = MaterialTheme.fleetColors
    val lifecycleOwner = LocalLifecycleOwner.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf("All") }
    var selectedBusId by rememberSaveable { mutableStateOf<Long?>(null) }
    var followBus by rememberSaveable { mutableStateOf(false) }
    var centeredOnSchool by rememberSaveable { mutableStateOf(false) }
    var userZoom by rememberSaveable { mutableFloatStateOf(1.0f) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }


    if (isFullscreen) {
        BackHandler { isFullscreen = false }
    }

    LaunchedEffect(buses, initialBusNum) {
        if (buses.isNotEmpty() && selectedBusId == null) {
            val match = if (!initialBusNum.isNullOrBlank()) {
                buses.find {
                    it.busNumber.equals(initialBusNum, ignoreCase = true) ||
                        it.shortNumber.equals(initialBusNum, ignoreCase = true)
                }
            } else null
            selectedBusId = match?.id ?: buses.first().id
            if (match != null) {
                followBus = true
                centeredOnSchool = false
            }
        }
    }




    val filteredBuses = remember(buses, activeFilter, searchQuery) {
        buses.filter { bus ->
            val matchStatus = activeFilter == "All" || bus.status == activeFilter
            val matchQuery = searchQuery.isBlank() ||
                bus.busNumber.contains(searchQuery.trim(), ignoreCase = true) ||
                bus.shortNumber.contains(searchQuery.trim(), ignoreCase = true) ||
                bus.currentTripName.contains(searchQuery.trim(), ignoreCase = true) ||
                bus.conductorName.contains(searchQuery.trim(), ignoreCase = true)
            matchStatus && matchQuery
        }
    }

    val selectedBus = if (filteredBuses.isEmpty()) {
        null
    } else {
        filteredBuses.find { it.id == selectedBusId } ?: filteredBuses.first()
    }

    val filterOptions = remember(buses) {
        listOf(
            "All" to buses.size,
            "Online" to buses.count { it.status == "Online" },
            "Offline" to buses.count { it.status == "Offline" },
            "Inactive" to buses.count { it.status == "Inactive" }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        if (!isFullscreen) {
            FleetTopHeader(
                title = "Live Fleet Tracking",
                subtitle = "Last refresh: $lastSyncText",
                leadingIcon = Icons.Filled.Map
            ) {
                FleetHeaderActionButton(
                    label = "Refresh",
                    icon = Icons.Filled.Refresh,
                    onClick = {
                        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                        val now = fmt.format(Date())
                        onRefreshLocations(now)
                    },
                    testTag = "map_refresh_button",
                    contentDescription = "Refresh bus locations"
                )
            }

            // Search, Filter & Telemetry Strip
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
                        placeholder = { Text("Search bus, trip, or conductor...") },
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
                            .testTag("map_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        filterOptions.forEach { (filterName, count) ->
                            val isActive = activeFilter == filterName
                            val chipBg by animateColorAsState(
                                targetValue = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                animationSpec = tween(150),
                                label = "mapFilterBg"
                            )
                            val chipFg by animateColorAsState(
                                targetValue = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                animationSpec = tween(150),
                                label = "mapFilterFg"
                            )
                            Surface(
                                shape = CircleShape,
                                color = chipBg,
                                contentColor = chipFg,
                                border = if (isActive) null else BorderStroke(1.dp, colors.border),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .clip(CircleShape)
                                    .clickable { activeFilter = filterName }
                                    .testTag("map_filter_$filterName")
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
            }
            HorizontalDivider(color = colors.border)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            val contentModifier = if (isFullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            }

            Column(
                modifier = contentModifier,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Surface(
                    shape = if (isFullscreen) MaterialTheme.shapes.extraSmall else MaterialTheme.shapes.large,
                    color = colors.surfaceCard,
                    border = if (isFullscreen) null else BorderStroke(1.dp, colors.border),
                    modifier = if (isFullscreen) {
                        Modifier.fillMaxSize().testTag("map_canvas_card")
                    } else {
                        Modifier.fillMaxWidth().height(330.dp).testTag("map_canvas_card")
                    }
                ) {
                    val visible=filteredBuses.map { it.id.toString() }.toSet()
                    val selected=selectedBus?.id?.toString().orEmpty()
                    val route=FleetSeedData.routesDirectory.find { it.id==FleetSeedData.liveRoutes[selected] }?.routeMap ?: RouteMapData()
                    val pins=FleetSeedData.livePins.filter { !it.bus || it.id in visible }
                    RoadMap(route.copy(pins=route.pins+pins),Modifier.fillMaxSize(),selected,
                        onSelect={ id -> selectedBusId=id.toLongOrNull() },
                        following=followBus,onFollow={followBus=it}) {
                        FilledTonalButton(onClick={ isFullscreen=!isFullscreen },modifier=Modifier.testTag("map_fullscreen_button")) {
                            Text(if(isFullscreen) "Exit" else "Expand")
                        }
                    }
                }

                if (!isFullscreen) {
                    // Selected Bus Detail Panel or Empty Search Card
                    if (selectedBus == null) {
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_empty_card"),
                            contentPadding = PaddingValues(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SearchOff,
                                    contentDescription = null,
                                    tint = colors.mutedText,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = "No buses match this filter",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try clearing the search query or selecting All buses.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                                if (searchQuery.isNotBlank() || activeFilter != "All") {
                                    OutlinedButton(
                                        onClick = {
                                            searchQuery = ""
                                            activeFilter = "All"
                                            centeredOnSchool = false
                                        },
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, colors.borderStrong),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = colors.surfaceCard,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("map_clear_filters_button")
                                    ) {
                                        Text(
                                            text = "Clear Filters",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val (badgeBg, badgeFg) = statusBadgeColors(selectedBus.status)
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_selected_bus_panel"),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${selectedBus.busNumber} — ${selectedBus.currentTripName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${selectedBus.currentTripType} Trip • Conductor: ${selectedBus.conductorName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedText
                                        )
                                    }
                                    StatusBadge(
                                        label = selectedBus.status,
                                        containerColor = badgeBg,
                                        contentColor = badgeFg
                                    )
                                }

                                if (selectedBus.isStaleGps) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = colors.errorTint,
                                        contentColor = colors.onErrorTint,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Warning,
                                                contentDescription = "Warning",
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (selectedBus.status == "Offline") {
                                                    "Bus is offline. GPS location is unavailable."
                                                } else {
                                                    "Bus is inactive. Showing last known GPS timestamp."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Boarded",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.mutedText
                                            )
                                            Text(
                                                text = "${selectedBus.boardedLabel} / ${selectedBus.capacityCount}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "ETA School",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.mutedText
                                            )
                                            Text(
                                                text = selectedBus.etaText,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Last GPS",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.mutedText
                                            )
                                            Text(
                                                text = selectedBus.lastGpsTime,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontFamily = FontFamily.Monospace,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        centeredOnSchool = false
                                        followBus = true
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("map_view_bus_location_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationSearching,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (followBus) "Following on Map" else "View Bus Location",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }

                        // Fleet List with Status Indicators
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("map_fleet_list_card"),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Fleet list (${filteredBuses.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                filteredBuses.forEachIndexed { idx, bus ->
                                    val isRowSelected = bus.id == selectedBus.id
                                    val (bBg, bFg) = statusBadgeColors(bus.status)
                                    val dotColor = when (bus.status) {
                                        "Online" -> colors.success
                                        "Offline" -> MaterialTheme.colorScheme.error
                                        else -> colors.warning
                                    }
                                    if (idx > 0) {
                                        HorizontalDivider(color = colors.border)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(MaterialTheme.shapes.small)
                                            .background(if (isRowSelected) colors.infoTint.copy(alpha = 0.45f) else Color.Transparent)
                                            .clickable {
                                                selectedBusId = bus.id
                                                centeredOnSchool = false
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                            .testTag("map_fleet_row_${bus.shortNumber}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${bus.busNumber} • ${bus.currentTripName}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${bus.conductorName} • ETA: ${bus.etaText}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.mutedText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        StatusBadge(
                                            label = bus.status,
                                            containerColor = bBg,
                                            contentColor = bFg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
