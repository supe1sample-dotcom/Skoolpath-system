package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertEntity
import com.example.data.local.BusEntity
import com.example.data.local.ConductorEntity
import com.example.data.local.FleetDatabase
import com.example.data.local.FleetPreferences
import com.example.data.local.NotificationSettings
import com.example.data.local.SessionState
import com.example.data.local.ThemeMode
import com.example.data.local.TripEntity
import com.example.data.local.TripRecordEntity
import com.example.data.repository.FleetRepository
import com.example.data.seed.FleetSeedData
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FleetLoginState(
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class FleetViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = FleetRepository(
        application, viewModelScope,
        preferences = FleetPreferences(application)
    )

    val notice = repository.notice
    val sessionState: StateFlow<SessionState> = repository.sessionFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SessionState()
    )

    val notificationSettings: StateFlow<NotificationSettings> = repository.notificationSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = NotificationSettings()
    )

    val themeMode: StateFlow<ThemeMode> = repository.themeModeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = ThemeMode.DARK
    )

    val buses: StateFlow<List<BusEntity>> = sessionState
        .flatMapLatest { repository.observeBuses(it.schoolId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val conductors: StateFlow<List<ConductorEntity>> = sessionState
        .flatMapLatest { repository.observeConductors(it.schoolId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val trips: StateFlow<List<TripEntity>> = sessionState
        .flatMapLatest { repository.observeTrips(it.schoolId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val records: StateFlow<List<TripRecordEntity>> = sessionState
        .flatMapLatest { repository.observeRecords(it.schoolId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val alerts: StateFlow<List<AlertEntity>> = sessionState
        .flatMapLatest { repository.observeAlerts(it.schoolId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _isActionProcessing = MutableStateFlow(false)
    val isActionProcessing: StateFlow<Boolean> = _isActionProcessing

    init {
        viewModelScope.launch {
            repository.restore()
        }
    }

    fun observeBus(busId: Long): Flow<BusEntity?> =
        repository.observeBusById(busId, sessionState.value.schoolId)

    fun observeConductor(conductorId: Long): Flow<ConductorEntity?> =
        repository.observeConductorById(conductorId, sessionState.value.schoolId)

    fun observeTrip(tripId: Long): Flow<TripEntity?> =
        repository.observeTripById(tripId, sessionState.value.schoolId)

    fun observeTripsByBus(busNumber: String): Flow<List<TripEntity>> =
        repository.observeTripsByBus(busNumber, sessionState.value.schoolId)

    private val _login = MutableStateFlow(FleetLoginState())
    val login: StateFlow<FleetLoginState> = _login

    private fun loginError(error: Throwable): String = when ((error as? com.example.data.ApiFailure)?.status) {
        401 -> "Invalid school code, username or password."
        403 -> "Fleet manager access required."
        429 -> "Too many attempts. Please wait before trying again."
        else -> "Unable to sign in. Check your connection and try again."
    }

    fun login(school:String, manager:String, password:String) {
        val current = login.value
        if (_isActionProcessing.value) return
        _isActionProcessing.value = true
        viewModelScope.launch {
            try {
                repository.signIn(school, manager, password).fold(
                    onSuccess = { _login.value = FleetLoginState() },
                    onFailure = { _login.value = current.copy(error = loginError(it)) }
                )
            } finally {
                _isActionProcessing.value = false
            }
        }
    }

    fun signOut(onComplete: () -> Unit) {
        viewModelScope.launch {
            repository.signOut()
            onComplete()
        }
    }

    fun toggleOfflineMode() {
        viewModelScope.launch {
            repository.setOfflineMode(!sessionState.value.isOfflineMode)
        }
    }

    fun setOnlineMode() {
        viewModelScope.launch {
            repository.setOfflineMode(false)
        }
    }

    fun addBus(
        busNumber: String,
        registrationNumber: String,
        onResult: (Result<Long>) -> Unit
    ) {
        addBus(
            busNumber = busNumber,
            registrationNumber = registrationNumber,
            status = "Offline",
            tripType = "Pickup",
            capacityCount = 28,
            onResult = onResult
        )
    }

    fun addBus(
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        onResult: (Result<Long>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.addBus(
                schoolId = sessionState.value.schoolId,
                busNumber = busNumber,
                registrationNumber = registrationNumber,
                existingBuses = buses.value,
                status = status,
                tripType = tripType,
                capacityCount = capacityCount
            )
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun updateBus(
        bus: BusEntity,
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.updateBus(
                bus = bus,
                busNumber = busNumber,
                registrationNumber = registrationNumber,
                status = status,
                tripType = tripType,
                capacityCount = capacityCount,
                existingBuses = buses.value
            )
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun deleteBus(busId: Long, onResult: (Result<Unit>) -> Unit) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.deleteBus(busId, sessionState.value.schoolId)
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun refreshBusTelemetry(busId: Long, timestamp: String) {
        viewModelScope.launch {
            repository.refreshBusTelemetry(busId, sessionState.value.schoolId, timestamp)
        }
    }

    fun refreshAllLocations(timestamp: String) {
        viewModelScope.launch {
            repository.refreshAllBusTelemetry(sessionState.value.schoolId, timestamp)
        }
    }

    fun stepSimulatedTelemetry(timestamp: String) {
        viewModelScope.launch {
            repository.stepSimulatedTelemetry(sessionState.value.schoolId, timestamp)
        }
    }

    fun addConductor(
        fullName: String,
        phone: String,
        username: String,
        onResult: (Result<Long>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.addConductor(
                schoolId = sessionState.value.schoolId,
                fullName = fullName,
                phone = phone,
                username = username,
                existingConductors = conductors.value
            )
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun updateConductor(
        conductor: ConductorEntity,
        newName: String,
        newPhone: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.updateConductor(conductor, newName, newPhone)
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun toggleConductorStatus(
        conductor: ConductorEntity,
        onComplete: (String) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            repository.toggleConductorStatus(conductor)
            _isActionProcessing.value = false

        }
    }

    fun deleteConductor(conductorId: Long, onComplete: () -> Unit) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            repository.deleteConductor(conductorId, sessionState.value.schoolId)
            _isActionProcessing.value = false

        }
    }

    fun generateTempPassword(): String = repository.generateTempPassword()

    fun addTrip(
        name: String,
        tripType: String,
        busNumber: String,
        conductorName: String,
        status: String = "Scheduled",
        scheduledTime: String? = null,
        onResult: (Result<Long>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.addTrip(
                schoolId = sessionState.value.schoolId,
                name = name,
                tripType = tripType,
                busNumber = busNumber,
                conductorName = conductorName,
                existingTrips = trips.value,
                status = status,
                scheduledTime = scheduledTime
            )
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun updateTrip(
        trip: TripEntity,
        newName: String,
        newType: String,
        newBus: String,
        newConductor: String,
        newStatus: String = trip.status,
        onResult: (Result<Unit>) -> Unit
    ) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.updateTrip(
                trip = trip,
                newName = newName,
                newType = newType,
                newBus = newBus,
                newConductor = newConductor,
                existingTrips = trips.value,
                newStatus = newStatus,
            )
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun toggleTripStatus(trip: TripEntity, onComplete: (String) -> Unit) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val nextStatus = repository.toggleTripStatus(trip)
            _isActionProcessing.value = false
            onComplete(nextStatus)
        }
    }

    fun setTripStatus(trip: TripEntity, nextStatus: String, onResult: (Result<String>) -> Unit) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            val result = repository.setTripStatus(trip, nextStatus)
            _isActionProcessing.value = false
            onResult(result)
        }
    }

    fun deleteTrip(tripId: Long, onComplete: () -> Unit) {
        if (_isActionProcessing.value) return
        viewModelScope.launch {
            _isActionProcessing.value = true
            repository.deleteTrip(tripId, sessionState.value.schoolId)
            _isActionProcessing.value = false

        }
    }

    fun markAlertRead(alert: AlertEntity) {
        viewModelScope.launch {
            repository.markAlertRead(alert)
        }
    }

    fun deleteAlert(alertId: Long) {
        viewModelScope.launch {
            repository.deleteAlert(alertId, sessionState.value.schoolId)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun updateNotificationSetting(key: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateNotificationSetting(key, enabled)
        }
    }
}
