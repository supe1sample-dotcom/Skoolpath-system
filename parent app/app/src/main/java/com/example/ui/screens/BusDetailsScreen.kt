package com.example.ui.screens
import com.example.*

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.ChildBusInfo
import com.example.ui.components.ChildSelectorChips
import com.example.ui.components.EtaSkeletonBlock
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.MapZoomControls
import com.example.ui.components.NotificationBellButton
import com.example.ui.components.SafeRideBackTopBar
import com.example.ui.components.SafeRideBottomNav
import com.example.ui.components.StudentStatusBadge
import com.example.ui.components.TripStatusBadge
import com.example.ui.components.pressScale
import com.example.ui.components.rememberAppHaptics
import com.example.ui.theme.SafeRideTheme
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun BusDetailsScreen(
    children: List<ChildBusInfo>,
    child: ChildBusInfo,

    unreadCount: Int,
    isRefreshingEta: Boolean,

    lastSavedStopName: String?,
    listState: LazyListState = rememberLazyListState(),
    onConsumeSavedStopFeedback: () -> Unit,
    onSelectChild: (String) -> Unit,
    onRefreshEta: () -> Unit,

    onNavigate: (String) -> Unit
) {
    BackHandler { onNavigate("home") }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberAppHaptics()

    LaunchedEffect(lastSavedStopName) {
        if (lastSavedStopName != null) {
            snackbarHostState.showSnackbar(
                context.getString(R.string.stop_updated_snackbar, lastSavedStopName)
            )
            onConsumeSavedStopFeedback()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            SafeRideBottomNav(
                currentRoute = "bus_details",
                onNavigate = onNavigate
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SafeRideBackTopBar(
                title = child.name,
                subtitle = "${child.busCode} • ${child.plateNumber}",
                backContentDescription = stringResource(R.string.cd_back_home),
                backTestTag = "back_button",
                onBack = { onNavigate("home") },
                trailingContent = {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = SafeRideTheme.extendedColors.blueBg
                    ) {
                        Text(
                            text = child.direction.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    NotificationBellButton(
                        unreadCount = unreadCount,
                        onClick = { onNavigate("notifications") },
                        testTag = "bus_details_notification_button"
                    )
                }
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "route_map_card", contentType = "route_map") {
                    LiveRouteMapCard(
                        child = child,

                    )
                }

                item(key = "eta_card", contentType = "eta_card") {
                    EstimatedArrivalCard(
                        child = child,
                        isRefreshingEta = isRefreshingEta,
                        onRefreshEta = {
                            if (!isRefreshingEta) {
                                haptics.tick()
                                onRefreshEta()
                            }
                        }
                    )
                }

                item(key = "student_status_card", contentType = "student_status") {
                    StudentStatusCard(child = child)
                }

                item(key = "bus_trip_card", contentType = "trip_summary") {
                    BusTripSummaryCard(
                        child = child,
                        onCallConductor = {
                            val phone = child.conductorPhone
                            if (phone.isNullOrBlank()) {
                                haptics.reject()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.call_conductor_missing_api)
                                    )
                                }
                            } else {
                                haptics.confirm()
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(phone)
                                    }
                                }
                            }
                        }
                    )
                }
                if (children.size > 1) {
                    item(key = "quick_child_switcher", contentType = "child_switcher") {
                        ChildSelectorChips(
                            children = children,
                            selectedChildId = child.id,
                            onSelectChild = onSelectChild,
                            chipTagPrefix = "bus_details_child_chip"
                        )
                    }
                }

                if (child.assignedStops.isNotEmpty()) {
                    item(key = "assigned_stops") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Assigned stops", style = MaterialTheme.typography.titleSmall)
                            child.assignedStops.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
                item(key = "stop_selector_card", contentType = "stop_selector") {
                    StopSelectorCard(
                        selectedStop = child.selectedStop,
                        onOpenStopSelection = {
                            haptics.tick()
                            onNavigate("stop_selection")
                        }
                    )
                }


            }
        }
    }
}

@Composable
private fun BusTripSummaryCard(
    child: ChildBusInfo,
    onCallConductor: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val callLabel = stringResource(R.string.cd_call_conductor)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.trip_status_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.mutedText
                    )
                    TripStatusBadge(isRunning = child.isRunning)
                }

                Text(
                    text = child.routeTime,
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.mutedText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = child.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.conductor_fmt, child.conductorName),
                        style = MaterialTheme.typography.bodySmall,
                        color = extended.mutedText
                    )
                }

                FilledTonalButton(
                    onClick = onCallConductor,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale()
                        .semantics { onClick(label = callLabel, action = null) }
                        .testTag("call_conductor_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = extended.blueBg,
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.call_action),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StopSelectorCard(
    selectedStop: String?,
    onOpenStopSelection: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val hasStop = !selectedStop.isNullOrBlank()
    val changeStopLabel = stringResource(R.string.cd_change_stop)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clickable(
                role = Role.Button,
                onClickLabel = changeStopLabel,
                onClick = onOpenStopSelection
            )
            .semantics(mergeDescendants = true) {}
            .animateContentSize()
            .testTag("stop_selector_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (hasStop) extended.blueBg else extended.warningBg
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (hasStop) MaterialTheme.colorScheme.secondary else extended.warning,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.selected_stop),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.mutedText
                    )
                    Text(
                        text = selectedStop ?: stringResource(R.string.select_your_stop),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (hasStop) MaterialTheme.colorScheme.onSurface else extended.warning
                    )
                    if (!hasStop) {
                        Text(
                            text = stringResource(R.string.select_stop_for_eta_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(99.dp),
                color = extended.primaryTint
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (hasStop) stringResource(R.string.change_action) else stringResource(R.string.select_a_stop),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveRouteMapCard(
    child: ChildBusInfo,

) {

    val extended = SafeRideTheme.extendedColors
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val mapBg = extended.blueBg

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = null,
                        tint = secondaryColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.live_route_map),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = stringResource(R.string.map_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = extended.mutedText
                )
            }

            androidx.compose.runtime.key(child.template,child.runningBusId) {
                androidx.compose.runtime.key(child.id, child.template, child.runningBusId) {
                    RoadMap(child.routeMap, Modifier.fillMaxWidth().height(260.dp), child.selectedStop.orEmpty())
                }
            }
        }
    }
}

@Composable
private fun EstimatedArrivalCard(
    child: ChildBusInfo,
    isRefreshingEta: Boolean,
    onRefreshEta: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val hasStop = !child.selectedStop.isNullOrBlank()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.estimated_arrival),
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.mutedText
                    )
                    when {
                        !hasStop -> {
                            Text(
                                text = stringResource(R.string.select_your_stop),
                                style = MaterialTheme.typography.titleLarge,
                                color = extended.warning
                            )
                            Text(
                                text = stringResource(R.string.select_stop_for_eta_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.mutedText
                            )
                        }
                        isRefreshingEta -> {
                            EtaSkeletonBlock()
                        }
                        child.isRunning && child.etaMinutes != null -> {
                            Text(
                                text = stringResource(R.string.eta_minutes_fmt, child.etaMinutes),
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (child.secondaryEtaMinutes != null) {
                                Text(
                                    text = stringResource(R.string.secondary_eta_fmt, child.secondaryEtaMinutes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        else -> {
                            Text(
                                text = stringResource(R.string.not_available),
                                style = MaterialTheme.typography.displayMedium,
                                color = extended.mutedText
                            )
                        }
                    }
                }

                Button(
                    onClick = onRefreshEta,
                    enabled = !isRefreshingEta && hasStop,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScale(enabled = !isRefreshingEta && hasStop)
                        .testTag("refresh_eta_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = extended.blueBg,
                        contentColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isRefreshingEta) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (isRefreshingEta) stringResource(R.string.refreshing) else stringResource(R.string.refresh_eta),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.to_stop_fmt,
                        child.selectedStop ?: stringResource(R.string.select_your_stop)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = extended.mutedText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.last_updated_fmt, child.lastUpdatedLabel),
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.mutedText
                )
            }
        }
    }
}

@Composable
private fun StudentStatusCard(child: ChildBusInfo) {
    val extended = SafeRideTheme.extendedColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.student_status),
                    style = MaterialTheme.typography.labelMedium,
                    color = extended.mutedText
                )
                Text(
                    text = child.statusTime,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            StudentStatusBadge(
                status = child.studentStatus,
                clockTime = child.statusClockTime
            )
        }
    }
}

