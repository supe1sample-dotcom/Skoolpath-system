package com.example.ui.screens
import com.example.*

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BusStopMarker
import com.example.ui.components.LocalReducedMotion
import com.example.ui.components.MapZoomControls
import com.example.ui.components.SafeRideBackTopBar
import com.example.ui.components.pressScale
import com.example.ui.components.rememberAppHaptics
import com.example.ui.theme.SafeRideTheme
import kotlin.math.roundToInt

@Composable
fun StopSelectionScreen(
    routeMap: RouteMapData = RouteMapData(),
    stops:List<BusStopMarker>, currentSelectedStop: String?,
    onSaveStop: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    BackHandler { onNavigate("bus_details") }

    var selectedStop by rememberSaveable(currentSelectedStop) {
        mutableStateOf(currentSelectedStop.orEmpty())
    }
    val canSave by remember(currentSelectedStop) {
        derivedStateOf { selectedStop.isNotEmpty() && selectedStop != currentSelectedStop.orEmpty() }
    }
    var isSaving by remember { mutableStateOf(false) }
    var isListMode by rememberSaveable { mutableStateOf(true) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val haptics = rememberAppHaptics()
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val extended = SafeRideTheme.extendedColors
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val roadOutline = MaterialTheme.colorScheme.outline
    val roadBase = extended.surfaceCard
    val mapBg = extended.blueBg
    val unselectedPinColor = extended.surfaceCard

    val selectedStopMarker = remember(stops,selectedStop) {
        stops.find { it.name == selectedStop }
    }
    val filteredStops = remember(stops,searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) stops
        else stops.filter { it.name.contains(q, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                SafeRideBackTopBar(
                    title = stringResource(R.string.select_bus_stop),
                    subtitle = stringResource(R.string.select_bus_stop_hint),
                    backContentDescription = stringResource(R.string.cd_back_bus_details),
                    backTestTag = "stop_back_button",
                    onBack = { onNavigate("bus_details") },
                    trailingContent = {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = extended.headerText.copy(alpha = 0.16f)
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                ViewModePill(
                                    label = stringResource(R.string.map_view),
                                    icon = Icons.Default.Map,
                                    selected = !isListMode,
                                    onClick = {
                                        haptics.tick()
                                        isListMode = false
                                    },
                                    testTag = "stop_mode_map"
                                )
                                ViewModePill(
                                    label = stringResource(R.string.list_view),
                                    icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                    selected = isListMode,
                                    onClick = {
                                        haptics.tick()
                                        isListMode = true
                                    },
                                    testTag = "stop_mode_list"
                                )
                            }
                        }
                    }
                )

                if (isListMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_stops_hint)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            haptics.tick()
                                            searchQuery = ""
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("stop_search_input")
                        )

                        if (filteredStops.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.no_matching_stops),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.mutedText
                                )
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(bottom = 180.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(
                                    items = filteredStops,
                                    key = { it.name },
                                    contentType = { "stop_card" }
                                ) { stop ->
                                    val onSelectStop = remember(stop.name) {
                                        {
                                            haptics.tick()
                                            selectedStop = stop.name
                                        }
                                    }
                                    Box(modifier = Modifier.animateItem()) {
                                        StopListCard(
                                            stop = stop,
                                            isSelected = selectedStop == stop.name,
                                            onClick = onSelectStop
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    RoadMap(routeMap, Modifier.fillMaxWidth().weight(1f), selectedStop,
                        onSelect = { name -> if (stops.any { it.name == name }) selectedStop = name })
                }
            }

            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .animateContentSize(),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                color = extended.surfaceCard,
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .background(extended.outlineStrong, RoundedCornerShape(99.dp))
                            .align(Alignment.CenterHorizontally)
                    )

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
                                text = stringResource(R.string.selected_stop),
                                style = MaterialTheme.typography.labelMedium,
                                color = extended.mutedText
                            )
                            Text(
                                text = if (selectedStop.isNotEmpty()) selectedStop else stringResource(R.string.no_stop_selected_yet),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selectedStop.isNotEmpty()) MaterialTheme.colorScheme.onSurface else extended.mutedText
                            )
                            val marker = selectedStopMarker
                            if (marker != null && marker.scheduledTime.isNotEmpty()) {
                                Text(
                                    text = "${stringResource(R.string.scheduled_stop_time_fmt, marker.scheduledTime)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (selectedStop.isNotEmpty() && !canSave) {
                                Text(
                                    text = stringResource(R.string.select_new_stop_hint),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.mutedText
                                )
                            }
                        }

                        if (selectedStop.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = extended.blueBg
                            ) {
                                Text(
                                    text = stringResource(R.string.one_selected),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (canSave && !isSaving) {
                                isSaving = true
                                haptics.confirm()
                                onSaveStop(selectedStop)
                            }
                        },
                        enabled = canSave && !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .pressScale(enabled = canSave && !isSaving)
                            .testTag("save_stop_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.save_stop),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) extended.surfaceCard else Color.Transparent,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "view_mode_bg_$label"
    )
    val fgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else extended.headerText,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "view_mode_fg_$label"
    )

    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 38.dp)
            .pressScale()
            .semantics {
                this.selected = selected
                role = Role.Tab
            }
            .testTag(testTag),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor
            )
        }
    }
}

@Composable
private fun StopListCard(
    stop: BusStopMarker,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "stop_card_border_${stop.name}"
    )
    val selectStopLabel = stringResource(R.string.cd_select_stop_item, stop.name)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale()
            .clickable(
                role = Role.Button,
                onClickLabel = selectStopLabel,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { selected = isSelected }
            .testTag("stop_list_item_${stop.name}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(width = if (isSelected) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    color = if (isSelected) extended.blueBg else MaterialTheme.colorScheme.surface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.secondary else extended.mutedText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stop.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (stop.scheduledTime.isNotEmpty()) {
                        Text(
                            text = "${stringResource(R.string.scheduled_stop_time_fmt, stop.scheduledTime)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.mutedText
                        )
                    }
                }
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun StopButton(
    name: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = SafeRideTheme.extendedColors
    val reducedMotion = LocalReducedMotion.current
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else extended.surfaceCard,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "stop_chip_bg_$name"
    )
    val fgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "stop_chip_fg_$name"
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .pressScale()
            .semantics { selected = isSelected; role = Role.Button }
            .testTag("stop_chip_$name"),
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        shadowElevation = 2.dp,
        onClick = onClick
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = fgColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
