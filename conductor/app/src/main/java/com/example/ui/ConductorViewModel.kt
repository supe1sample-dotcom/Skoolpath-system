package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.device.GpsLocationMonitor
import com.example.data.device.NetworkMonitor
import com.example.data.local.AppDatabase
import com.example.data.local.AttendanceEntity
import com.example.data.local.ConductorPreferences
import com.example.data.local.ConductorPrefsState
import com.example.data.local.RoutePathEntity
import com.example.data.local.StudentEntity
import com.example.data.local.SyncEventEntity
import com.example.data.local.TripEntity
import com.example.data.local.TripLogEntity
import com.example.data.repository.ActionResult
import com.example.data.repository.ConductorRepository
import com.example.data.repository.UndoFeedbackNotice
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ConductorUiState(
    val isReady: Boolean = false,
    val prefs: ConductorPrefsState = ConductorPrefsState(),
    val isOnline: Boolean = true,
    val trips: List<TripEntity> = emptyList(),
    val selectedTrip: TripEntity? = null,
    val activeRunningTrip: TripEntity? = null,
    val students: List<StudentEntity> = emptyList(),
    val attendanceByTrip: Map<String, Map<String, AttendanceEntity>> = emptyMap(),
    val syncEvents: List<SyncEventEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val tripLogs: List<TripLogEntity> = emptyList(),
    val routePaths: List<RoutePathEntity> = emptyList(),
    val undoFeedback: UndoFeedbackNotice? = null,
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val settingsSavedVisible: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ConductorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val prefs = ConductorPreferences(application)
    private val networkMonitor = NetworkMonitor(application)
    private val gpsMonitor = GpsLocationMonitor(application)
    private val repository = ConductorRepository(db, prefs, networkMonitor, gpsMonitor, com.example.data.BackendApi.get(application))

    private val isReady = MutableStateFlow(false)
    private val isProcessing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val settingsSavedVisible = MutableStateFlow(false)

    private val scopedDataFlow = prefs.prefsFlow
        .map { it.schoolId to it.username }
        .distinctUntilChanged()
        .flatMapLatest { (schoolId, conductorId) ->
            combine(
                repository.observeTrips(schoolId, conductorId),
                repository.observeStudents(schoolId),
                repository.observeAttendance(schoolId),
                repository.observeSyncEvents(),
                repository.observeTripLogs(),
                repository.observeRoutePaths()
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                ScopedRoomSnapshot(
                    trips = values[0] as List<TripEntity>,
                    students = values[1] as List<StudentEntity>,
                    attendance = values[2] as List<AttendanceEntity>,
                    syncEvents = values[3] as List<SyncEventEntity>,
                    tripLogs = values[4] as List<TripLogEntity>,
                    routePaths = values[5] as List<RoutePathEntity>
                )
            }
        }

    val uiState: StateFlow<ConductorUiState> = combine(
        isReady,
        prefs.prefsFlow,
        repository.effectiveOnlineFlow,
        scopedDataFlow,
        repository.undoFeedback,
        isProcessing,
        statusMessage,
        settingsSavedVisible,
        repository.assignedStops
    ) { values ->
        val ready = values[0] as Boolean
        val prefState = values[1] as ConductorPrefsState
        val online = values[2] as Boolean
        val room = values[3] as ScopedRoomSnapshot
        val undo = values[4] as UndoFeedbackNotice?
        val processing = values[5] as Boolean
        val message = values[6] as String?
        val savedBadge = values[7] as Boolean

        val attendanceMap = room.attendance
            .groupBy { it.tripId }
            .mapValues { (_, list) -> list.associateBy { it.studentId } }
        val selectedTrip = room.trips.find { it.id == prefState.selectedTripId } ?: room.trips.firstOrNull()
        @Suppress("UNCHECKED_CAST")
        val stops=(values[8] as Map<String,Map<String,Int>>)[selectedTrip?.id].orEmpty()
        val roster=attendanceMap[selectedTrip?.id]?.keys ?: stops.keys
        val runningTrip = room.trips.firstOrNull { it.status == "Running" }
        val pendingCount = room.syncEvents.count { !it.synced }

        ConductorUiState(
            isReady = ready,
            prefs = prefState,
            isOnline = online,
            trips = room.trips,
            selectedTrip = selectedTrip,
            activeRunningTrip = runningTrip,
            students = room.students.filter {it.id in roster}.map {it.copy(stopId=stops[it.id]?:0)},
            attendanceByTrip = attendanceMap,
            syncEvents = room.syncEvents,
            pendingSyncCount = pendingCount,
            tripLogs = room.tripLogs,
            routePaths = room.routePaths,
            undoFeedback = undo,
            isProcessing = processing,
            statusMessage = message,
            settingsSavedVisible = savedBadge
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ConductorUiState()
    )

    init {
        viewModelScope.launch {
            repository.restoreSession()
            isReady.value = true
        }
        viewModelScope.launch {
            repository.effectiveOnlineFlow.collect { online ->
                if (online) {
                    repository.syncPendingIfOnline()
                }
            }
        }
    }

    fun hasLocationPermission(): Boolean = gpsMonitor.hasLocationPermission()

    fun isLocationServiceEnabled(): Boolean = gpsMonitor.isLocationServiceEnabled()

    fun onLocationPermissionResult() {
        viewModelScope.launch {
            repository.refreshGpsStatusOnPermissionResult()
        }
    }

    fun onAppResumed() {
        viewModelScope.launch {
            repository.syncPendingIfOnline()
            repository.refreshGpsStatusOnPermissionResult()
        }
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    fun login(school:String,username: String, password: String, onSuccess: () -> Unit) {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.login(username, password,school)) {
                is ActionResult.Success -> {
                    statusMessage.value = null
                    onSuccess()
                }
                is ActionResult.Error -> {
                    statusMessage.value = res.message
                }
            }
            isProcessing.value = false
        }
    }

    fun reviewRejected(eventId:String) {
        viewModelScope.launch {
            statusMessage.value=when(val result=repository.reviewRejected(eventId)){
                is ActionResult.Error->result.message
                ActionResult.Success->"Rejected chain archived locally. Current server state restored."
            }
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            repository.signOut()
            onSignedOut()
        }
    }

    fun selectTrip(tripId: String) {
        viewModelScope.launch {
            repository.selectTrip(tripId)
        }
    }

    fun toggleConnectivity() {
        viewModelScope.launch {
            repository.toggleSimulatedConnectivity()
        }
    }

    fun synchronizeNow() {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.synchronizeNow()) {
                is ActionResult.Success -> statusMessage.value = null
                is ActionResult.Error -> statusMessage.value = res.message
            }
            isProcessing.value = false
        }
    }

    fun markAttendance(
        tripId: String,
        student: StudentEntity,
        newStatus: String,
        forceOverride: Boolean = false
    ) {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.markAttendance(tripId, student, newStatus, forceOverride)) {
                is ActionResult.Success -> Unit
                is ActionResult.Error -> statusMessage.value = res.message
            }
            isProcessing.value = false
        }
    }

    fun undoLastAttendanceAction() {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.undoLastAttendanceAction()) {
                is ActionResult.Success -> Unit
                is ActionResult.Error -> statusMessage.value = res.message
            }
            isProcessing.value = false
        }
    }

    fun dismissUndoBar() {
        viewModelScope.launch {
            repository.clearLastAction()
        }
    }

    fun dismissUndoFeedback() {
        repository.dismissUndoFeedback()
    }

    fun saveStudentOrder(reordered: List<StudentEntity>) {
        viewModelScope.launch {
            repository.saveStudentOrder(reordered)
        }
    }

    fun startTrip(tripId: String, onSuccess: () -> Unit = {}) {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.startTrip(tripId)) {
                is ActionResult.Success -> {
                    statusMessage.value = null
                    onSuccess()
                }
                is ActionResult.Error -> statusMessage.value = res.message
            }
            isProcessing.value = false
        }
    }

    fun endTrip(tripId: String, onSuccess: () -> Unit) {
        if (isProcessing.value) return
        viewModelScope.launch {
            isProcessing.value = true
            when (val res = repository.endTrip(tripId)) {
                is ActionResult.Success -> {
                    statusMessage.value = null
                    onSuccess()
                }
                is ActionResult.Error -> statusMessage.value = res.message
            }
            isProcessing.value = false
        }
    }

    fun selectRoutePath(tripId: String, pathId: String) {
        viewModelScope.launch {
            repository.selectRoutePath(tripId, pathId)
        }
    }

    fun addRoutePath(tripId: String, name: String, stops: String, distance: String) {
        viewModelScope.launch {
            repository.addRoutePath(tripId, name, stops, distance)
        }
    }

    fun updateSettings(
        confirmEndTrip: Boolean? = null,
        lockMarkedAttendance: Boolean? = null,
        pendingReminder: Boolean? = null,
        darkMode: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateSetting(confirmEndTrip, lockMarkedAttendance, pendingReminder, darkMode)
            settingsSavedVisible.value = true
            delay(1500)
            settingsSavedVisible.value = false
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            settingsSavedVisible.value = true
            delay(1500)
            settingsSavedVisible.value = false
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.cleanup()
    }

    private data class ScopedRoomSnapshot(
        val trips: List<TripEntity>,
        val students: List<StudentEntity>,
        val attendance: List<AttendanceEntity>,
        val syncEvents: List<SyncEventEntity>,
        val tripLogs: List<TripLogEntity>,
        val routePaths: List<RoutePathEntity>
    )
}
