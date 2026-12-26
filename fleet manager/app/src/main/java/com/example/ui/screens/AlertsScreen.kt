package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertEntity
import com.example.ui.components.FleetCard
import com.example.ui.components.FleetTopHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.statusBadgeColors
import com.example.ui.theme.fleetColors
import kotlinx.coroutines.delay
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    alerts: List<AlertEntity>,
    onBackClick: () -> Unit,
    onDeleteAlert: (Long) -> Unit,
    onRead: (AlertEntity) -> Unit = {}
) {
    val colors = MaterialTheme.fleetColors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf("All") }

    var pendingDeleteAlert by remember { mutableStateOf<AlertEntity?>(null) }
    var undoProgress by remember { mutableFloatStateOf(1f) }
    var undoSecondsLeft by remember { mutableIntStateOf(5) }

    val filterOptions = listOf("All", "High", "Medium", "Normal")

    val filteredAlerts = remember(alerts, searchQuery, activeFilter, pendingDeleteAlert) {
        val q = searchQuery.trim().lowercase()
        alerts.filter { alert ->
            if (pendingDeleteAlert?.id == alert.id) return@filter false
            val matchPriority = activeFilter == "All" || alert.priority == activeFilter
            val matchQuery = q.isEmpty() ||
                alert.type.lowercase().contains(q) ||
                alert.busNumber.lowercase().contains(q) ||
                alert.tripName.lowercase().contains(q)
            matchPriority && matchQuery
        }
    }

    // Timer countdown for the Undo popup before permanently deleting the alert
    LaunchedEffect(pendingDeleteAlert?.id) {
        val target = pendingDeleteAlert ?: return@LaunchedEffect
        val totalMs = 5000L
        val stepMs = 50L
        var elapsed = 0L
        undoProgress = 1f
        undoSecondsLeft = 5
        while (elapsed < totalMs) {
            delay(stepMs)
            elapsed += stepMs
            val remaining = (totalMs - elapsed).coerceAtLeast(0L)
            undoProgress = remaining.toFloat() / totalMs.toFloat()
            undoSecondsLeft = ceil(remaining / 1000.0).toInt().coerceAtLeast(1)
        }
        onDeleteAlert(target.id)
        pendingDeleteAlert = null
    }

    // Commit any pending deletion if user leaves the Alerts screen before the timer finishes
    DisposableEffect(Unit) {
        onDispose {
            pendingDeleteAlert?.let { onDeleteAlert(it.id) }
        }
    }

    fun stageDelete(alert: AlertEntity) {
        onDeleteAlert(alert.id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        FleetTopHeader(
            title = "Alerts",
            subtitle = "Tap to mark as read • deletion unavailable",
            onBackClick = onBackClick,
            backContentDescription = "Back"
        )

        // Search & Priority Filters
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
                    placeholder = { Text("Search alert, bus, or trip...") },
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
                        .testTag("alerts_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filterOptions.forEach { filterName ->
                        val isActive = activeFilter == filterName
                        Surface(
                            shape = CircleShape,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            contentColor = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            border = if (isActive) null else BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .clip(CircleShape)
                                .clickable { activeFilter = filterName }
                                .testTag("alerts_filter_$filterName")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(text = filterName, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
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
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = if (pendingDeleteAlert != null) 96.dp else 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredAlerts.isEmpty()) {
                    item {
                        val hasFilters = searchQuery.isNotBlank() || activeFilter != "All"
                        FleetCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alerts_empty_card"),
                            contentPadding = PaddingValues(24.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsOff,
                                    contentDescription = null,
                                    tint = colors.mutedText,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (hasFilters) "No alerts match this filter" else "All caught up",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (hasFilters) {
                                        "Clear your search or switch priority filters to see active alerts."
                                    } else {
                                        "No active fleet alerts right now."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText
                                )
                                if (hasFilters) {
                                    OutlinedButton(
                                        onClick = {
                                            searchQuery = ""
                                            activeFilter = "All"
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
                                            .testTag("alerts_clear_filters_button")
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
                    items(filteredAlerts, key = { it.id }) { alert ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.StartToEnd) {
                                    stageDelete(alert)
                                    true
                                } else {
                                    false
                                }
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = false,
                            backgroundContent = {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete alert",
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Delete",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clickable { onRead(alert) }
                                .testTag("alert_swipe_${alert.id}")
                        ) {
                            val (badgeBg, badgeFg) = statusBadgeColors(alert.priority)
                            FleetCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("alert_card_${alert.id}"),
                                borderColor = colors.border,
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = alert.type,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            StatusBadge(
                                                label = alert.priority,
                                                containerColor = badgeBg,
                                                contentColor = badgeFg
                                            )
                                        }
                                        Text(
                                            text = alert.timeText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.mutedText
                                        )
                                    }

                                    Text(
                                        text = "${alert.busNumber} • ${alert.tripName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )

                                    if (!alert.inactiveFor.isNullOrBlank()) {
                                        Text(
                                            text = "Inactive for ${alert.inactiveFor}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.onErrorTint
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Timed Undo Popup
            androidx.compose.animation.AnimatedVisibility(
                visible = pendingDeleteAlert != null,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .widthIn(max = 568.dp)
            ) {
                val target = pendingDeleteAlert
                if (target != null) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = colors.headerContainer,
                        contentColor = colors.onHeaderContainer,
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alerts_undo_popup")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Deleted ${target.type}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onHeaderContainer
                                    )
                                    Text(
                                        text = "${target.busNumber} • Removing in ${undoSecondsLeft}s",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onHeaderContainer.copy(alpha = 0.85f)
                                    )
                                }
                                TextButton(
                                    onClick = { pendingDeleteAlert = null },
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("alerts_undo_delete_button")
                                ) {
                                    Text(
                                        text = "UNDO",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.undoAccent
                                    )
                                }
                            }
                            LinearProgressIndicator(
                                progress = { undoProgress },
                                color = colors.undoAccent,
                                trackColor = colors.onHeaderContainer.copy(alpha = 0.2f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
