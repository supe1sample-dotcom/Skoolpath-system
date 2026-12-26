package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudentEntity
import com.example.ui.ConductorUiState
import com.example.ui.components.ActiveTripOfflineWarningBanner
import com.example.ui.components.BackIconBox
import com.example.ui.theme.SkoolColors

@Composable
fun StudentAttendanceScreen(
    state: ConductorUiState,
    onBack: () -> Unit,
    onMarkAttendance: (tripId: String, student: StudentEntity, status: String, forceOverride: Boolean) -> Unit,
    onUndo: () -> Unit,
    onSaveStudentOrder: (List<StudentEntity>) -> Unit,
    onClearMessage: () -> Unit
) {
    val trip = state.selectedTrip ?: state.trips.firstOrNull()
    val tripId = trip?.id.orEmpty()
    val isPickup = (trip?.type ?: "Pickup") == "Pickup"
    val primaryAction = if (isPickup) "Boarded" else "Deboarded"
    val isTripRunning = trip?.status == "Running"

    val tripAtt = state.attendanceByTrip[tripId].orEmpty()
    val schoolClock = remember(state.prefs.schoolZone) { SchoolClock(state.prefs.schoolZone) }
    val pickupAbsences = remember(trip, state.trips, state.attendanceByTrip, state.prefs.schoolZone) {
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val local = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone(state.prefs.schoolZone)
        }
        fun day(start: String?) = start?.let { runCatching { local.format(parser.parse(it.take(19))!!) }.getOrNull() }
        val date = day(trip?.startedAt)
        if (isPickup || date == null) emptySet() else state.trips
            .filter { it.type == "Pickup" && day(it.startedAt) == date }
            .flatMap { state.attendanceByTrip[it.id].orEmpty().values }
            .filter { it.status == "Absent" }.map { it.studentId }.toSet()
    }
    val allStudents = state.students.filter { it.id in tripAtt }

    var currentFilter by rememberSaveable { mutableStateOf("All") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isRearrangeMode by remember { mutableStateOf(false) }
    var draftOrder by remember(allStudents, isRearrangeMode) {
        mutableStateOf(allStudents)
    }

    val total = allStudents.size
    val primaryCount = allStudents.count { (tripAtt[it.id]?.status ?: "Pending") == primaryAction }
    val absentCount = allStudents.count { (tripAtt[it.id]?.status ?: "Pending") == "Absent" }
    val pendingCount = (total - primaryCount - absentCount).coerceAtLeast(0)
    val processed = primaryCount + absentCount

    val q = searchQuery.trim().lowercase()
    val displayStudents = if (isRearrangeMode) {
        draftOrder
    } else {
        allStudents.filter { student ->
            val st = tripAtt[student.id]?.status ?: "Pending"
            val matchesFilter = currentFilter == "All" || st == currentFilter
            val matchesQuery = q.isEmpty() ||
                student.name.lowercase().contains(q) ||
                student.admissionNo.lowercase().contains(q) ||
                student.id.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val serialIndexById = remember(allStudents) {
        allStudents.mapIndexed { idx, s -> s.id to idx + 1 }.toMap()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SkoolColors.Background)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header
            Surface(
                color = SkoolColors.Surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            BackIconBox(
                                contentDescription = "Back to Trip Details",
                                onClick = onBack
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trip?.name ?: "Student Attendance",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SkoolColors.OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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

                        Surface(
                            onClick = {
                                if (!isRearrangeMode) {
                                    draftOrder = allStudents
                                    isRearrangeMode = true
                                } else {
                                    isRearrangeMode = false
                                }
                            },
                            color = if (isRearrangeMode) SkoolColors.Primary else SkoolColors.Surface,
                            contentColor = if (isRearrangeMode) SkoolColors.OnPrimary else SkoolColors.Primary,
                            shape = RoundedCornerShape(12.dp),
                            border = if (isRearrangeMode) null else BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("rearrange_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (isRearrangeMode) "Editing" else "Rearrange",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // Trip Type & Processed Summary Row
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            color = SkoolColors.InfoTint,
                            contentColor = SkoolColors.OnInfoTint,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = trip?.type ?: "Pickup",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "$processed / $total Students Processed",
                            style = MaterialTheme.typography.labelMedium,
                            color = SkoolColors.OnSurfaceSubtle
                        )
                    }

                    // Instant Search Bar
                    Surface(
                        color = SkoolColors.SurfaceSubtle,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SkoolColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = SkoolColors.OnSurfaceSubtle,
                                modifier = Modifier.size(20.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search name, admission no., or ID...",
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
                                        .testTag("student_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = SkoolColors.OnSurfaceSubtle,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Filter Pills
                    val filterOptions = listOf(
                        "All" to "All ($total)",
                        "Pending" to "Pending ($pendingCount)",
                        primaryAction to "$primaryAction ($primaryCount)",
                        "Absent" to "Absent ($absentCount)"
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(filterOptions, key = { it.first }) { (key, label) ->
                            val selected = currentFilter == key
                            Surface(
                                onClick = { currentFilter = key },
                                color = if (selected) SkoolColors.Primary else SkoolColors.SurfaceSubtle,
                                contentColor = if (selected) SkoolColors.OnPrimary else SkoolColors.OnSurfaceSubtle,
                                shape = RoundedCornerShape(999.dp),
                                border = if (selected) null else BorderStroke(1.dp, SkoolColors.Border),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("filter_pill_$key")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(text = label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)

            if (!state.isOnline && (isTripRunning || state.activeRunningTrip != null)) {
                ActiveTripOfflineWarningBanner(
                    title = "Server unavailable during active trip",
                    subtitle = "Attendance is saved locally with timestamps and will sync automatically when online."
                )
            }

            if(isTripRunning && state.prefs.lastAction?.tripId==tripId){
                androidx.compose.material3.TextButton(onClick=onUndo,enabled=!state.isProcessing,modifier=Modifier.testTag("undo_attendance")){
                    Text("Undo last mark · "+state.prefs.lastAction?.studentName.orEmpty())
                }
            }
            // Rearrange Banner
            AnimatedVisibility(visible = isRearrangeMode) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(SkoolColors.InfoTint)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Use arrows to reorder stop pickup order",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkoolColors.OnInfoTint,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                onSaveStudentOrder(draftOrder)
                                isRearrangeMode = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkoolColors.Primary,
                                contentColor = SkoolColors.OnPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("save_order_button")
                        ) {
                            Text("Save order", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
                }
            }

            if (!isTripRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SkoolColors.WarningTint)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (trip?.status == "Completed") {
                            "Trip is Completed · Attendance is locked."
                        } else {
                            "Trip has not started · Start trip from Trip Details to mark attendance."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = SkoolColors.OnWarningTint
                    )
                }
                HorizontalDivider(color = SkoolColors.Border, thickness = 1.dp)
            }

            if (!state.statusMessage.isNullOrEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SkoolColors.ErrorTint)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = state.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SkoolColors.OnErrorTint,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearMessage, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Dismiss message",
                            tint = SkoolColors.OnErrorTint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Student List
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (displayStudents.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .padding(24.dp)
                    ) {
                        Surface(
                            color = SkoolColors.Surface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SkoolColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonSearch,
                                    contentDescription = null,
                                    tint = SkoolColors.OnSurfaceSubtle,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No matching students",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SkoolColors.OnSurface
                                )
                                Text(
                                    text = "Try clearing your search or switching the filter.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkoolColors.OnSurfaceSubtle
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxSize()
                    ) {
                        if (isRearrangeMode) {
                            itemsIndexed(
                                items = displayStudents,
                                key = { _, s -> s.id }
                            ) { idx, student ->
                                val serial = (idx + 1).toString().padStart(2, '0')
                                RearrangeStudentRow(
                                    serial = serial,
                                    student = student,
                                    canMoveUp = idx > 0,
                                    canMoveDown = idx < displayStudents.lastIndex,
                                    onMoveUp = {
                                        if (idx > 0) {
                                            val mutable = draftOrder.toMutableList()
                                            val item = mutable.removeAt(idx)
                                            mutable.add(idx - 1, item)
                                            draftOrder = mutable
                                        }
                                    },
                                    onMoveDown = {
                                        if (idx < draftOrder.lastIndex) {
                                            val mutable = draftOrder.toMutableList()
                                            val item = mutable.removeAt(idx)
                                            mutable.add(idx + 1, item)
                                            draftOrder = mutable
                                        }
                                    }
                                )
                            }
                        } else {
                            items(
                                items = displayStudents,
                                key = { it.id }
                            ) { student ->
                                val serial = (serialIndexById[student.id] ?: 1).toString().padStart(2, '0')
                                val record = tripAtt[student.id]
                                val status = record?.status ?: "Pending"
                                val time = record?.capturedTime?.let { schoolClock.time(it) }
                                val isLocked = !isTripRunning ||
                                    (state.prefs.lockMarkedAttendance && status != "Pending") ||
                                    state.isProcessing

                                StudentAttendanceRow(
                                    serial = serial,
                                    student = student,
                                    status = status,
                                    capturedTime = time,
                                    hideDrop = student.id in pickupAbsences,
                                    primaryAction = primaryAction,
                                    isTripRunning = isTripRunning,
                                    isProcessing = state.isProcessing,
                                    isLocked = isLocked,
                                    onMarkPrimary = { onMarkAttendance(tripId, student, primaryAction, false) },
                                    onMarkAbsent = { onMarkAttendance(tripId, student, "Absent", false) },
                                    onLongPressAbsentOverride = { onMarkAttendance(tripId, student, "Absent", true) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentAttendanceRow(
    serial: String,
    student: StudentEntity,
    status: String,
    capturedTime: String?,
    hideDrop: Boolean,
    primaryAction: String,
    isTripRunning: Boolean,
    isProcessing: Boolean,
    isLocked: Boolean,
    onMarkPrimary: () -> Unit,
    onMarkAbsent: () -> Unit,
    onLongPressAbsentOverride: () -> Unit
) {
    val isPrimarySelected = status == primaryAction
    val isAbsentSelected = status == "Absent"
    val canLongPressToAbsent = isTripRunning && isPrimarySelected && !isProcessing

    val haptic = LocalHapticFeedback.current
    var isHoldingAbsent by remember(student.id, status) { mutableStateOf(false) }
    val holdProgress = remember(student.id, status) { Animatable(0f) }

    LaunchedEffect(isHoldingAbsent, canLongPressToAbsent) {
        if (isHoldingAbsent && canLongPressToAbsent) {
            holdProgress.snapTo(0f)
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 2500, easing = LinearEasing)
            )
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            isHoldingAbsent = false
            holdProgress.snapTo(0f)
            onLongPressAbsentOverride()
        } else {
            holdProgress.snapTo(0f)
        }
    }

    val statusText = when (status) {
        "Boarded" -> "Boarded · ${capturedTime ?: "--"}"
        "Deboarded" -> if (hideDrop) "Absent on pickup" else "Deboarded · ${capturedTime ?: "--"}"
        "Absent" -> "Absent · ${capturedTime ?: "--"}"
        else -> "Pending"
    }
    val statusColor = when (status) {
        "Boarded" -> SkoolColors.OnSuccessTint
        "Deboarded" -> SkoolColors.OnInfoTint
        "Absent" -> SkoolColors.OnErrorTint
        else -> SkoolColors.OnSurfaceSubtle
    }

    val primaryBg = when {
        isPrimarySelected && primaryAction == "Boarded" -> SkoolColors.Success
        isPrimarySelected -> SkoolColors.Secondary
        isLocked -> SkoolColors.Disabled
        else -> SkoolColors.SurfaceSubtle
    }
    val primaryFg = when {
        isPrimarySelected -> SkoolColors.OnSuccess
        isLocked -> SkoolColors.OnDisabled
        else -> SkoolColors.OnSurface
    }

    val absentBg = when {
        isAbsentSelected -> SkoolColors.Error
        canLongPressToAbsent -> SkoolColors.ErrorTint
        isLocked -> SkoolColors.Disabled
        else -> SkoolColors.SurfaceSubtle
    }
    val absentFg = when {
        isAbsentSelected -> SkoolColors.OnError
        isHoldingAbsent && holdProgress.value > 0.35f -> SkoolColors.OnError
        canLongPressToAbsent -> SkoolColors.OnErrorTint
        isLocked -> SkoolColors.OnDisabled
        else -> SkoolColors.OnSurface
    }
    val holdFillColor = SkoolColors.Error

    Surface(
        color = SkoolColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SkoolColors.Border),
        shadowElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_row_${student.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Surface(
                color = SkoolColors.SurfaceSubtle,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = serial,
                        style = MaterialTheme.typography.labelMedium,
                        color = SkoolColors.OnSurfaceSubtle
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = SkoolColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hideDrop) Surface(
                    color = primaryBg,
                    contentColor = primaryFg,
                    shape = RoundedCornerShape(10.dp),
                    border = if (!isPrimarySelected && !isLocked) BorderStroke(1.dp, SkoolColors.Border) else null,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (!isLocked) Modifier.clickable(onClick = onMarkPrimary) else Modifier)
                        .testTag("btn_${primaryAction.lowercase()}_${student.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = if (primaryAction == "Boarded") Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = primaryAction,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = primaryAction,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    color = absentBg,
                    contentColor = absentFg,
                    shape = RoundedCornerShape(10.dp),
                    border = when {
                        canLongPressToAbsent -> BorderStroke(1.dp, SkoolColors.Error.copy(alpha = 0.5f))
                        !isAbsentSelected && !isLocked -> BorderStroke(1.dp, SkoolColors.Border)
                        else -> null
                    },
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(
                            when {
                                canLongPressToAbsent -> Modifier.pointerInput(student.id, status, isTripRunning) {
                                    detectTapGestures(
                                        onPress = {
                                            isHoldingAbsent = true
                                            tryAwaitRelease()
                                            isHoldingAbsent = false
                                        }
                                    )
                                }
                                !isLocked -> Modifier.clickable(onClick = onMarkAbsent)
                                else -> Modifier
                            }
                        )
                        .testTag("btn_absent_${student.id}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.drawBehind {
                            val p = holdProgress.value.coerceIn(0f, 1f)
                            if (p > 0f) {
                                drawRect(
                                    color = holdFillColor,
                                    size = size.copy(width = size.width * p)
                                )
                            }
                        }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cancel,
                                contentDescription = if (canLongPressToAbsent) "Hold 2.5 seconds to mark Absent" else "Absent",
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Absent",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RearrangeStudentRow(
    serial: String,
    student: StudentEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit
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
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.DragIndicator,
                contentDescription = null,
                tint = SkoolColors.OnSurfaceSubtle,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$serial · ${student.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = SkoolColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${student.admissionNo} · ${student.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkoolColors.OnSurfaceSubtle,
                    maxLines = 1
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    color = SkoolColors.SurfaceSubtle,
                    contentColor = if (canMoveUp) SkoolColors.OnSurface else SkoolColors.Disabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SkoolColors.Border),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ArrowUpward,
                            contentDescription = "Move up",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    color = SkoolColors.SurfaceSubtle,
                    contentColor = if (canMoveDown) SkoolColors.OnSurface else SkoolColors.Disabled,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SkoolColors.Border),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.ArrowDownward,
                            contentDescription = "Move down",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
