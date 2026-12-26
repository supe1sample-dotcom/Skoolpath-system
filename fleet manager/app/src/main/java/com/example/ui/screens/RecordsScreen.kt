package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TripRecordEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetTopHeader
import com.example.ui.theme.fleetColors

@Composable
fun RecordsScreen(
    records: List<TripRecordEntity>,
    initialBusFilter: String? = null,
    initialTypeFilter: String? = null
) {
    val colors = MaterialTheme.fleetColors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var dateFilter by rememberSaveable { mutableStateOf("All Dates") }
    var busFilter by rememberSaveable {
        mutableStateOf(
            if (!initialBusFilter.isNullOrBlank()) {
                if (initialBusFilter.startsWith("Bus ")) initialBusFilter else "Bus $initialBusFilter"
            } else {
                "All Buses"
            }
        )
    }
    var typeFilter by rememberSaveable {
        mutableStateOf(
            if (!initialTypeFilter.isNullOrBlank()) initialTypeFilter else "All Types"
        )
    }

    val dateOptions = remember(records) {
        listOf("All Dates") + records.map { it.date }.distinct()
    }
    val busOptions = remember(records) {
        listOf("All Buses") + records.map { "Bus ${it.busShortNum}" }.distinct().sorted()
    }
    val typeOptions = listOf("All Types", "Pickup", "Drop")

    val filteredRecords = remember(records, searchQuery, dateFilter, busFilter, typeFilter) {
        val q = searchQuery.trim().lowercase()
        records.filter { r ->
            val busLabel = "Bus ${r.busShortNum}"
            val matchQ = q.isEmpty() ||
                busLabel.lowercase().contains(q) ||
                r.busShortNum.contains(q) ||
                r.tripName.lowercase().contains(q) ||
                r.conductorName.lowercase().contains(q)
            val matchD = dateFilter == "All Dates" || r.date == dateFilter
            val matchB = busFilter == "All Buses" || busLabel == busFilter
            val matchT = typeFilter == "All Types" || r.tripType == typeFilter
            matchQ && matchD && matchB && matchT
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "Trip Records",
            subtitle = "Historical trip log",
            leadingIcon = Icons.Filled.ReceiptLong
        )

        Surface(
            color = colors.surfaceCard,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        .testTag("records_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RecordFilterDropdown(
                        selected = dateFilter,
                        options = dateOptions,
                        onSelect = { dateFilter = it },
                        modifier = Modifier.weight(1f),
                        testTag = "records_filter_date"
                    )
                    RecordFilterDropdown(
                        selected = busFilter,
                        options = busOptions,
                        onSelect = { busFilter = it },
                        modifier = Modifier.weight(1f),
                        testTag = "records_filter_bus"
                    )
                    RecordFilterDropdown(
                        selected = typeFilter,
                        options = typeOptions,
                        onSelect = { typeFilter = it },
                        modifier = Modifier.weight(1f),
                        testTag = "records_filter_type"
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
                    .widthIn(max = 600.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredRecords.isEmpty()) {
                    item {
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("records_empty_card"),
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
                                    text = "No trip records found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Try clearing your search or changing the date and bus filters.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    textAlign = TextAlign.Center
                                )
                                val hasActiveFilter = searchQuery.isNotBlank() ||
                                    dateFilter != "All Dates" ||
                                    busFilter != "All Buses" ||
                                    typeFilter != "All Types"
                                if (hasActiveFilter) {
                                    OutlinedButton(
                                        onClick = {
                                            searchQuery = ""
                                            dateFilter = "All Dates"
                                            busFilter = "All Buses"
                                            typeFilter = "All Types"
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
                                            .testTag("records_clear_filters_button")
                                    ) {
                                        Text(
                                            text = "Clear Filters",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("records_table_card"),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            // Table Header Row: Bus | Trip | Date | Start | End
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Bus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.width(32.dp)
                                )
                                Text(
                                    text = "Trip",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Date",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText,
                                    modifier = Modifier.width(50.dp)
                                )
                                Text(
                                    text = "Start",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText,
                                    modifier = Modifier.width(60.dp)
                                )
                                Text(
                                    text = "End",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedText,
                                    modifier = Modifier.width(60.dp)
                                )
                            }
                            HorizontalDivider(color = colors.border)

                            filteredRecords.forEachIndexed { index, record ->
                                val (circleBg, circleFg) = recordBusCircleColors(record.busShortNum)
                                val shortDate = record.date.substringBeforeLast(" ")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .padding(horizontal = 8.dp, vertical = 8.dp)
                                        .testTag("record_row_${record.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(circleBg)
                                            .semantics {
                                                contentDescription = "Bus ${record.busShortNum}"
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = record.busShortNum,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = circleFg
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = record.tripName,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val isPickup = record.tripType.equals("Pickup", ignoreCase = true)
                                        Surface(
                                            shape = MaterialTheme.shapes.extraSmall,
                                            color = if (isPickup) colors.infoTint else colors.warningTint,
                                            contentColor = if (isPickup) colors.onInfoTint else colors.onWarningTint
                                        ) {
                                            Text(
                                                text = record.tripType,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = shortDate,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.mutedText,
                                        maxLines = 1,
                                        modifier = Modifier.width(50.dp)
                                    )
                                    Text(
                                        text = record.startTime,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        modifier = Modifier.width(60.dp)
                                    )
                                    Text(
                                        text = record.endTime,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        modifier = Modifier.width(60.dp)
                                    )
                                }
                                Text(
                                    text = listOf(record.date, record.duration, record.conductorName, record.status).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal=16.dp, vertical=6.dp)
                                )
                                if (index < filteredRecords.lastIndex) {
                                    HorizontalDivider(color = colors.border)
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
private fun RecordFilterDropdown(
    selected: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val colors = MaterialTheme.fleetColors
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, colors.borderStrong),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable { expanded = true }
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selected,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = option, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun recordBusCircleColors(busShortNum: String): Pair<Color, Color> {
    val colors = MaterialTheme.fleetColors
    return when (busShortNum) {
        "04" -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        "14" -> MaterialTheme.colorScheme.secondary to MaterialTheme.colorScheme.onSecondary
        "08" -> colors.warning to Color.White
        "19" -> colors.success to Color.White
        else -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
    }
}
