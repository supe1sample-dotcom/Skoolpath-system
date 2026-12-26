package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TripLogEntity
import com.example.ui.ConductorUiState
import com.example.ui.components.BackIconBox
import com.example.ui.components.ConnectivityPill
import com.example.ui.theme.SkoolColors
import kotlin.math.abs

private data class TripLogPalette(
    val accent: Color,
    val rowTint: Color,
    val badgeTint: Color,
    val onBadgeTint: Color
)

@Composable
private fun paletteForTrip(tripId: String): TripLogPalette = when (tripId) {
    "trip-morning-pickup" -> TripLogPalette(
        accent = SkoolColors.Info,
        rowTint = SkoolColors.InfoTint.copy(alpha = 0.55f),
        badgeTint = SkoolColors.InfoTint,
        onBadgeTint = SkoolColors.OnInfoTint
    )
    "trip-afternoon-drop" -> TripLogPalette(
        accent = SkoolColors.Warning,
        rowTint = SkoolColors.WarningTint.copy(alpha = 0.65f),
        badgeTint = SkoolColors.WarningTint,
        onBadgeTint = SkoolColors.OnWarningTint
    )
    "trip-activity-drop" -> TripLogPalette(
        accent = SkoolColors.PurpleAccent,
        rowTint = SkoolColors.PurpleTint.copy(alpha = 0.65f),
        badgeTint = SkoolColors.PurpleTint,
        onBadgeTint = SkoolColors.OnPurpleTint
    )
    else -> {
        val fallbacks = listOf(
            TripLogPalette(
                accent = SkoolColors.TealAccent,
                rowTint = SkoolColors.TealTint.copy(alpha = 0.6f),
                badgeTint = SkoolColors.TealTint,
                onBadgeTint = SkoolColors.OnTealTint
            ),
            TripLogPalette(
                accent = SkoolColors.Success,
                rowTint = SkoolColors.SuccessTint.copy(alpha = 0.55f),
                badgeTint = SkoolColors.SuccessTint,
                onBadgeTint = SkoolColors.OnSuccessTint
            )
        )
        fallbacks[abs(tripId.hashCode()) % fallbacks.size]
    }
}

private data class TripLogRowItem(
    val tripId: String,
    val tripName: String,
    val tripType: String,
    val dayGroup: String,
    val dateLabel: String,
    val startTime: String?,
    val endTime: String?
)

private data class TripLogDayGroup(
    val dateLabel: String,
    val heading: String,
    val items: List<TripLogRowItem>
)

@Composable
fun TripLogsScreen(
    state: ConductorUiState,
    onBack: () -> Unit,
    onToggleConnectivity: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dayFilter by rememberSaveable { mutableStateOf("All") }
    var actionFilter by rememberSaveable { mutableStateOf("All") }
    var tripFilter by rememberSaveable { mutableStateOf("All") }
    var typeFilter by rememberSaveable { mutableStateOf("All") }
    var filtersExpanded by rememberSaveable { mutableStateOf(false) }

    val drawerFilterCount = (if (actionFilter != "All") 1 else 0) +
        (if (tripFilter != "All") 1 else 0) +
        (if (typeFilter != "All") 1 else 0)
    val hasActiveFilter = searchQuery.isNotBlank() || dayFilter != "All" || drawerFilterCount > 0

    val rows = remember(state.tripLogs, state.prefs.schoolZone) { buildTripRows(state.tripLogs, SchoolClock(state.prefs.schoolZone)) }

    val q = searchQuery.trim().lowercase()
    val filteredRows = remember(rows, dayFilter, actionFilter, tripFilter, typeFilter, q) {
        rows.filter { row ->
            val matchDay = dayFilter == "All" || row.dayGroup == dayFilter
            val matchAction = when (actionFilter) {
                "Started" -> row.startTime != null
                "Ended" -> row.endTime != null
                else -> true
            }
            val matchTrip = tripFilter == "All" || row.tripId == tripFilter
            val matchType = typeFilter == "All" || row.tripType == typeFilter
            val matchQuery = q.isEmpty() ||
                "${row.tripName} ${row.dateLabel} ${row.startTime.orEmpty()} ${row.endTime.orEmpty()} ${row.tripType}"
                    .lowercase().contains(q)
            matchDay && matchAction && matchTrip && matchType && matchQuery
        }
    }

    val groups = remember(filteredRows) {
        val ordered = LinkedHashMap<String, MutableList<TripLogRowItem>>()
        filteredRows.forEach { row ->
            ordered.getOrPut(row.dateLabel) { mutableListOf() }.add(row)
        }
        ordered.map { (label, items) ->
            val heading = when (label) {
                "Today" -> "Today"
                else -> label
            }
            TripLogDayGroup(dateLabel = label, heading = heading, items = items)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
    ) {
        // Sticky Header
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
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        BackIconBox(
                            contentDescription = "Back",
                            onClick = onBack
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trip logs",
                                style = MaterialTheme.typography.headlineMedium,
                                color = SkoolColors.OnSurface
                            )
                            Text(
                                text = "${displayBus(state.prefs.busNumber)} · ${state.prefs.busRegistration}",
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

                // Compact Sticky Search & Filter Bar
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = SkoolColors.SurfaceSubtle,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = SkoolColors.OnSurfaceSubtle,
                                    modifier = Modifier.size(18.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search trip or time...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = SkoolColors.OnSurfaceSubtle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = SkoolColors.OnSurface),
                                        cursorBrush = SolidColor(SkoolColors.Primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("logs_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear search",
                                            tint = SkoolColors.OnSurfaceSubtle,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = { filtersExpanded = !filtersExpanded },
                            color = SkoolColors.SurfaceSubtle,
                            contentColor = SkoolColors.OnSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("logs_toggle_filters_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Filters", style = MaterialTheme.typography.labelMedium)
                                if (drawerFilterCount > 0) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(SkoolColors.Primary)
                                    ) {
                                        Text(
                                            text = drawerFilterCount.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SkoolColors.OnPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Day Filter Pills
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val dayPills = listOf(
                            "All" to "All",
                            "Today" to "Today",
                            "Yesterday" to "Yesterday",
                            "Older" to "Older"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(dayPills, key = { it.first }) { (key, label) ->
                                val selected = dayFilter == key
                                Surface(
                                    onClick = { dayFilter = key },
                                    color = if (selected) SkoolColors.Primary else SkoolColors.SurfaceSubtle,
                                    contentColor = if (selected) SkoolColors.OnPrimary else SkoolColors.OnSurfaceSubtle,
                                    shape = RoundedCornerShape(999.dp),
                                    border = if (selected) null else BorderStroke(1.dp, SkoolColors.Border),
                                    modifier = Modifier
                                        .heightIn(min = 30.dp)
                                        .testTag("day_filter_$key")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${filteredRows.size} ${if (filteredRows.size == 1) "trip" else "trips"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnSurfaceSubtle
                        )
                    }

                    // Collapsible Filters Drawer
                    AnimatedVisibility(visible = filtersExpanded) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp)
                        ) {
                            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                LogDropdownFilterChip(
                                    label = if (actionFilter == "All") "All events" else actionFilter,
                                    options = listOf("All" to "All events", "Started" to "Started", "Ended" to "Ended"),
                                    onSelected = { actionFilter = it },
                                    modifier = Modifier.weight(1f)
                                )
                                LogDropdownFilterChip(
                                    label = rows.firstOrNull { it.tripId==tripFilter }?.tripName ?: "All trips",
                                    options = listOf("All" to "All trips") + rows.distinctBy { it.tripId }.map { it.tripId to it.tripName },
                                    onSelected = { tripFilter = it },
                                    modifier = Modifier.weight(1f)
                                )
                                LogDropdownFilterChip(
                                    label = if (typeFilter == "All") "All types" else typeFilter,
                                    options = listOf(
                                        "All" to "All types",
                                        "pickup" to "Boarding",
                                        "drop" to "Deboarding"
                                    ),
                                    onSelected = { typeFilter = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (hasActiveFilter) {
                                Text(
                                    text = "Clear all filters",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkoolColors.Primary,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .clip(RoundedCornerShape(4.dp))
                                        .clickable {
                                            searchQuery = ""
                                            dayFilter = "All"
                                            actionFilter = "All"
                                            tripFilter = "All"
                                            typeFilter = "All"
                                        }
                                        .padding(2.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }
        }

        // Date-Grouped Timeline
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (groups.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .padding(16.dp)
                ) {
                    Surface(
                        color = SkoolColors.Surface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = SkoolColors.OnSurfaceSubtle,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "No matching trip logs",
                                style = MaterialTheme.typography.titleMedium,
                                color = SkoolColors.OnSurface
                            )
                            Text(
                                text = "Try adjusting your search or filter settings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkoolColors.OnSurfaceSubtle
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                ) {
                    items(groups, key = { it.dateLabel }) { group ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp)
                            ) {
                                Text(
                                    text = group.heading,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkoolColors.OnSurface
                                )
                                Text(
                                    text = "${group.items.size} ${if (group.items.size == 1) "trip" else "trips"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                            }

                            Surface(
                                color = SkoolColors.Surface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SkoolColors.Border),
                                shadowElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    // Table Header
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(SkoolColors.SurfaceSubtle)
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Trip",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SkoolColors.OnSurfaceSubtle,
                                            modifier = Modifier.weight(1.4f)
                                        )
                                        Text(
                                            text = "Start",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SkoolColors.OnSurfaceSubtle,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.75f)
                                        )
                                        Text(
                                            text = "End",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SkoolColors.OnSurfaceSubtle,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                    }

                                    group.items.forEach { row ->
                                        val palette = paletteForTrip(row.tripId)
                                        HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(palette.rowTint)
                                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                                .testTag("log_row_${row.dateLabel}_${row.tripId}")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.weight(1.4f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(4.dp)
                                                        .height(28.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(palette.accent)
                                                )
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = row.tripName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = SkoolColors.OnSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Surface(
                                                        color = palette.badgeTint,
                                                        contentColor = palette.onBadgeTint,
                                                        shape = RoundedCornerShape(999.dp),
                                                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f))
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(palette.accent)
                                                            )
                                                            Text(
                                                                text = when (row.tripType) { "pickup" -> "Boarding"; "drop" -> "Deboarding"; else -> row.tripType },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = palette.onBadgeTint
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Text(
                                                text = row.startTime ?: "—",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SkoolColors.OnSurface,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.75f)
                                            )

                                            Box(
                                                contentAlignment = Alignment.CenterEnd,
                                                modifier = Modifier.weight(0.85f)
                                            ) {
                                                if (row.endTime != null) {
                                                    Text(
                                                        text = row.endTime,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = SkoolColors.OnSurface,
                                                        textAlign = TextAlign.End
                                                    )
                                                } else {
                                                    Surface(
                                                        color = SkoolColors.SuccessTint,
                                                        contentColor = SkoolColors.OnSuccessTint,
                                                        shape = RoundedCornerShape(999.dp),
                                                        border = BorderStroke(1.dp, SkoolColors.Success.copy(alpha = 0.28f))
                                                    ) {
                                                        Text(
                                                            text = "Running",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
            }
        }
    }
}

@Composable
private fun LogDropdownFilterChip(
    label: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            color = SkoolColors.SurfaceSubtle,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, SkoolColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = SkoolColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = SkoolColors.OnSurfaceSubtle,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (value, display) ->
                DropdownMenuItem(
                    text = { Text(display, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        expanded = false
                        onSelected(value)
                    }
                )
            }
        }
    }
}

private fun buildTripRows(logs: List<TripLogEntity>, clock: SchoolClock): List<TripLogRowItem> {
    val rows = mutableListOf<TripLogRowItem>()
    val indexMap = HashMap<String, Int>()
    logs.forEach { log ->
        val dateKey = clock.date(log.time)
        val key = log.id.substringBeforeLast(":")
        val idx = indexMap[key]
        if (idx == null) {
            indexMap[key] = rows.size
            rows.add(
                TripLogRowItem(
                    tripId = log.tripId,
                    tripName = log.tripName,
                    tripType = log.tripType,
                    dayGroup = clock.group(log.time),
                    dateLabel = dateKey,
                    startTime = if (log.action == "Started") clock.time(log.time) else null,
                    endTime = if (log.action == "Ended") clock.time(log.time) else null
                )
            )
        } else {
            val current = rows[idx]
            rows[idx] = current.copy(
                dateLabel = if (log.action == "Started") dateKey else current.dateLabel,
                dayGroup = if (log.action == "Started") clock.group(log.time) else current.dayGroup,
                startTime = if (log.action == "Started" && current.startTime == null) clock.time(log.time) else current.startTime,
                endTime = if (log.action == "Ended" && current.endTime == null) clock.time(log.time) else current.endTime
            )
        }
    }
    return rows
}
