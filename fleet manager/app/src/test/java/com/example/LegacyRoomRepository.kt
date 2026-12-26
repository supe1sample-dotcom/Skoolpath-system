// Historical demo harness for the original screen suite only.
package com.example.data.repository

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
import com.example.data.seed.LegacyFleetFixture
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

class LegacyRoomRepository(
    private val database: FleetDatabase,
    private val preferences: FleetPreferences
) {
    private val seedMutex = Mutex()

    private val busDao = database.busDao()
    private val conductorDao = database.conductorDao()
    private val tripDao = database.tripDao()
    private val recordDao = database.tripRecordDao()
    private val alertDao = database.alertDao()

    val sessionFlow: Flow<SessionState> = preferences.sessionFlow
    val notificationSettingsFlow: Flow<NotificationSettings> = preferences.notificationSettingsFlow
    val themeModeFlow: Flow<ThemeMode> = preferences.themeModeFlow

    suspend fun ensureSeeded(schoolId: String = LegacyFleetFixture.DEFAULT_SCHOOL_ID) {
        seedMutex.withLock {
            if (busDao.countBuses(schoolId) == 0) {
                busDao.insertAll(LegacyFleetFixture.buses)
            }
            if (conductorDao.countConductors(schoolId) == 0) {
                conductorDao.insertAll(LegacyFleetFixture.conductors)
            }
            if (tripDao.countTrips(schoolId) == 0) {
                tripDao.insertAll(LegacyFleetFixture.trips)
            }
            if (recordDao.countRecords(schoolId) == 0) {
                recordDao.insertAll(LegacyFleetFixture.records)
            }
            if (alertDao.countAlerts(schoolId) == 0) {
                alertDao.insertAll(LegacyFleetFixture.alerts)
            }
        }
    }

    fun observeBuses(schoolId: String): Flow<List<BusEntity>> = busDao.observeBuses(schoolId)
    fun observeBusById(busId: Long, schoolId: String): Flow<BusEntity?> = busDao.observeBusById(busId, schoolId)

    fun observeConductors(schoolId: String): Flow<List<ConductorEntity>> = conductorDao.observeConductors(schoolId)
    fun observeConductorById(conductorId: Long, schoolId: String): Flow<ConductorEntity?> =
        conductorDao.observeConductorById(conductorId, schoolId)

    fun observeTrips(schoolId: String): Flow<List<TripEntity>> = tripDao.observeTrips(schoolId)
    fun observeTripById(tripId: Long, schoolId: String): Flow<TripEntity?> = tripDao.observeTripById(tripId, schoolId)
    fun observeTripsByBus(busNumber: String, schoolId: String): Flow<List<TripEntity>> =
        tripDao.observeTripsByBus(busNumber, schoolId)

    fun observeRecords(schoolId: String): Flow<List<TripRecordEntity>> = recordDao.observeRecords(schoolId)

    fun observeAlerts(schoolId: String): Flow<List<AlertEntity>> = alertDao.observeAlerts(schoolId)

    suspend fun signIn(schoolCode: String, username: String, password: String): Result<Unit> {
        val normalizedCode = schoolCode.trim().uppercase()
        val normalizedUser = username.trim()
        val normalizedPass = password.trim()
        return if (normalizedCode == "SCH-204" && normalizedUser == "fleet.admin" && normalizedPass == "Fleet@2026") {
            ensureSeeded(normalizedCode)
            preferences.signIn(normalizedCode, normalizedUser)
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Invalid school code, username, or password."))
        }
    }

    suspend fun signOut() = preferences.signOut()
    suspend fun setOfflineMode(offline: Boolean) = preferences.setOfflineMode(offline)
    suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    suspend fun updateNotificationSetting(key: String, enabled: Boolean) =
        preferences.updateNotificationSetting(key, enabled)

    suspend fun addBus(
        schoolId: String,
        busNumber: String,
        registrationNumber: String,
        existingBuses: List<BusEntity>,
        status: String = "Offline",
        tripType: String = "Pickup",
        capacityCount: Int = 28
    ): Result<Long> {
        val cleanNum = busNumber.trim()
        val cleanReg = registrationNumber.trim()
        if (cleanNum.isEmpty() || cleanReg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Bus number and registration number are required."))
        }
        if (capacityCount !in 10..80) {
            return Result.failure(IllegalArgumentException("Bus capacity must be between 10 and 80 seats."))
        }
        if (existingBuses.any { it.busNumber.equals(cleanNum, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Bus number must be unique."))
        }
        if (existingBuses.any { it.registrationNumber.equals(cleanReg, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Vehicle registration number must be unique."))
        }
        val mapSlot = existingBuses.size % 4
        val (xFrac, yFrac) = when (mapSlot) {
            0 -> 0.28f to 0.72f
            1 -> 0.72f to 0.32f
            2 -> 0.34f to 0.36f
            else -> 0.66f to 0.68f
        }
        val insertedId = busDao.insert(
            BusEntity(
                schoolId = schoolId,
                busNumber = cleanNum,
                registrationNumber = cleanReg,
                status = status,
                conductorName = "Unassigned",
                maintenanceStatus = "Ready",
                lastUpdatedBy = "fleet.admin",
                currentTripName = "Unassigned",
                currentTripType = tripType,
                boardedCount = 0,
                capacityCount = capacityCount,
                etaText = if (status == "Online") "15 mins" else "ETA unavailable",
                lastGpsTime = if (status == "Online") "Just now" else "No GPS signal",
                mapXFraction = xFrac,
                mapYFraction = yFrac
            )
        )
        return Result.success(insertedId)
    }

    suspend fun updateBus(
        bus: BusEntity,
        busNumber: String,
        registrationNumber: String,
        status: String,
        tripType: String,
        capacityCount: Int,
        existingBuses: List<BusEntity>
    ): Result<Unit> {
        val cleanNum = busNumber.trim()
        val cleanReg = registrationNumber.trim()
        if (cleanNum.isEmpty() || cleanReg.isEmpty()) {
            return Result.failure(IllegalArgumentException("Bus number and registration number are required."))
        }
        if (capacityCount !in 10..80) {
            return Result.failure(IllegalArgumentException("Bus capacity must be between 10 and 80 seats."))
        }
        if (existingBuses.any { it.id != bus.id && it.busNumber.equals(cleanNum, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Bus number must be unique."))
        }
        if (existingBuses.any { it.id != bus.id && it.registrationNumber.equals(cleanReg, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Vehicle registration number must be unique."))
        }
        val nextEta = when {
            status != "Online" -> "ETA unavailable"
            bus.etaText == "ETA unavailable" -> "14 mins"
            else -> bus.etaText
        }
        val nextGps = when {
            status == "Offline" -> "No GPS signal"
            bus.lastGpsTime == "No GPS signal" -> "Just now"
            else -> bus.lastGpsTime
        }
        busDao.update(
            bus.copy(
                busNumber = cleanNum,
                registrationNumber = cleanReg,
                status = status,
                currentTripType = tripType,
                capacityCount = capacityCount,
                boardedCount = bus.boardedCount.coerceAtMost(capacityCount),
                etaText = nextEta,
                lastGpsTime = nextGps
            )
        )
        if (!bus.busNumber.equals(cleanNum, ignoreCase = false)) {
            tripDao.getAllTrips(bus.schoolId)
                .filter { it.busNumber == bus.busNumber }
                .forEach { t -> tripDao.update(t.copy(busNumber = cleanNum)) }
        }
        return Result.success(Unit)
    }

    suspend fun deleteBus(busId: Long, schoolId: String): Result<Unit> {
        val bus = busDao.getBusById(busId, schoolId)
            ?: return Result.failure(IllegalArgumentException("Bus not found."))
        val activeTrip = tripDao.getAllTrips(schoolId)
            .firstOrNull { it.busNumber.equals(bus.busNumber, ignoreCase = true) && it.status == "Ongoing" }
        if (activeTrip != null) {
            return Result.failure(
                IllegalStateException("Cannot delete ${bus.busNumber} while active trip \"${activeTrip.name}\" is running.")
            )
        }
        busDao.deleteById(busId, schoolId)
        return Result.success(Unit)
    }

    suspend fun refreshBusTelemetry(busId: Long, schoolId: String, timestamp: String) {
        val bus = busDao.getBusById(busId, schoolId) ?: return
        if (bus.status == "Online") {
            val currentMins = bus.etaText.substringBefore(" ").toIntOrNull() ?: 12
            val nextMins = if (currentMins > 3) currentMins - 1 else 14
            busDao.update(
                bus.copy(
                    etaText = "$nextMins mins",
                    lastGpsTime = timestamp
                )
            )
        } else if (bus.status == "Inactive") {
            busDao.update(bus.copy(lastGpsTime = timestamp))
        }
    }

    suspend fun refreshAllBusTelemetry(schoolId: String, timestamp: String) {
        busDao.getBusList(schoolId).forEach { bus ->
            if (bus.status == "Online") {
                val currentMins = bus.etaText.substringBefore(" ").toIntOrNull() ?: 12
                val nextMins = if (currentMins > 3) currentMins - 1 else 15
                busDao.update(
                    bus.copy(
                        etaText = "$nextMins mins",
                        lastGpsTime = timestamp
                    )
                )
            }
        }
    }

    suspend fun stepSimulatedTelemetry(schoolId: String, timestamp: String) {
        val schoolX = 185f / 360f
        val schoolY = 142f / 320f
        busDao.getBusList(schoolId).forEach { bus ->
            if (bus.status == "Online") {
                val dx = schoolX - bus.mapXFraction
                val dy = schoolY - bus.mapYFraction
                val distSq = dx * dx + dy * dy
                val (nextX, nextY) = if (distSq < 0.0025f) {
                    when ((bus.id % 4).toInt()) {
                        0 -> 0.16f to 0.72f
                        1 -> 0.76f to 0.28f
                        2 -> 0.24f to 0.24f
                        else -> 0.70f to 0.74f
                    }
                } else {
                    (bus.mapXFraction + dx * 0.06f).coerceIn(0.08f, 0.90f) to
                        (bus.mapYFraction + dy * 0.06f).coerceIn(0.10f, 0.88f)
                }
                val currentMins = bus.etaText.substringBefore(" ").toIntOrNull() ?: 12
                val nextMins = if (distSq < 0.0025f) 18 else (currentMins - 1).coerceAtLeast(2)
                busDao.update(
                    bus.copy(
                        mapXFraction = nextX,
                        mapYFraction = nextY,
                        etaText = "$nextMins mins",
                        lastGpsTime = timestamp
                    )
                )
            }
        }
    }

    suspend fun addConductor(
        schoolId: String,
        fullName: String,
        phone: String,
        username: String,
        existingConductors: List<ConductorEntity>
    ): Result<Long> {
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanUser = username.trim()
        if (cleanName.isEmpty() || cleanPhone.isEmpty() || cleanUser.isEmpty()) {
            return Result.failure(IllegalArgumentException("Full name, phone number, and username are required."))
        }
        if (existingConductors.any { it.username.equals(cleanUser, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("Username must be unique."))
        }
        val id = conductorDao.insert(
            ConductorEntity(
                schoolId = schoolId,
                fullName = cleanName,
                username = cleanUser,
                phone = cleanPhone,
                status = "Active",
                currentTrip = "Unassigned",
                previousTripsSerialized = ""
            )
        )
        return Result.success(id)
    }

    suspend fun updateConductor(
        conductor: ConductorEntity,
        newName: String,
        newPhone: String
    ): Result<Unit> {
        val cleanName = newName.trim()
        val cleanPhone = newPhone.trim()
        if (cleanName.isEmpty() || cleanPhone.isEmpty()) {
            return Result.failure(IllegalArgumentException("Full name and phone number are required."))
        }
        conductorDao.update(
            conductor.copy(
                fullName = cleanName,
                phone = cleanPhone
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleConductorStatus(conductor: ConductorEntity): String {
        val nextStatus = if (conductor.status == "Active") "Disabled" else "Active"
        // Preserve previousTripsSerialized and currentTrip history when disabling
        conductorDao.update(conductor.copy(status = nextStatus))
        return nextStatus
    }

    suspend fun deleteConductor(conductorId: Long, schoolId: String) {
        conductorDao.deleteById(conductorId, schoolId)
    }

    fun generateTempPassword(): String {
        val digits = Random.nextInt(1000, 10000)
        return "Tmp#$digits"
    }

    suspend fun addTrip(
        schoolId: String,
        name: String,
        tripType: String,
        busNumber: String,
        conductorName: String,
        existingTrips: List<TripEntity>,
        status: String = "Scheduled",
        routeName: String = LegacyFleetFixture.routeOptions.first().name,
        scheduledTime: String? = null
    ): Result<Long> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Trip name is required."))
        }
        if (busNumber.isBlank()) {
            return Result.failure(IllegalArgumentException("Please select a bus."))
        }
        val allTrips = tripDao.getAllTrips(schoolId).ifEmpty { existingTrips }
        if (status == "Ongoing") {
            val activeConflict = allTrips.firstOrNull {
                it.busNumber.equals(busNumber, ignoreCase = true) && it.status == "Ongoing"
            }
            if (activeConflict != null) {
                return Result.failure(
                    IllegalStateException("$busNumber already has an active trip (${activeConflict.name}). Only one active trip per bus is allowed.")
                )
            }
        }
        val id = tripDao.insert(
            TripEntity(
                schoolId = schoolId,
                name = cleanName,
                tripType = tripType,
                busNumber = busNumber,
                conductorName = conductorName.ifBlank { "Unassigned" },
                status = status,
                scheduledTime = scheduledTime?.takeIf { it.isNotBlank() }
                    ?: if (tripType == "Pickup") "07:45 AM" else "03:30 PM",
                activeRoute = routeName.ifBlank { LegacyFleetFixture.routeOptions.first().name }
            )
        )
        syncAssignmentsForNames(schoolId, listOf(busNumber), listOf(conductorName))
        return Result.success(id)
    }

    suspend fun updateTrip(
        trip: TripEntity,
        newName: String,
        newType: String,
        newBus: String,
        newConductor: String,
        existingTrips: List<TripEntity>,
        newStatus: String = trip.status,
        newRoute: String = trip.activeRoute
    ): Result<Unit> {
        val cleanName = newName.trim()
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Trip name is required."))
        }
        val allTrips = tripDao.getAllTrips(trip.schoolId).ifEmpty { existingTrips }
        if (newStatus == "Ongoing") {
            val activeConflict = allTrips.firstOrNull {
                it.id != trip.id &&
                    it.busNumber.equals(newBus, ignoreCase = true) &&
                    it.status == "Ongoing"
            }
            if (activeConflict != null) {
                return Result.failure(
                    IllegalStateException("$newBus already has an active trip (${activeConflict.name}). Only one active trip per bus is allowed.")
                )
            }
        }
        tripDao.update(
            trip.copy(
                name = cleanName,
                tripType = newType,
                busNumber = newBus,
                conductorName = newConductor.ifBlank { "Unassigned" },
                status = newStatus,
                activeRoute = newRoute.ifBlank { trip.activeRoute }
            )
        )
        syncAssignmentsForNames(
            schoolId = trip.schoolId,
            busNumbers = listOf(trip.busNumber, newBus),
            conductorNames = listOf(trip.conductorName, newConductor)
        )
        return Result.success(Unit)
    }

    suspend fun updateTripRoute(trip: TripEntity, routeName: String) {
        tripDao.update(trip.copy(activeRoute = routeName))
    }

    suspend fun toggleTripStatus(trip: TripEntity): String {
        val nextStatus = if (trip.status == "Disabled") "Scheduled" else "Disabled"
        tripDao.update(trip.copy(status = nextStatus))
        syncAssignmentsForNames(trip.schoolId, listOf(trip.busNumber), listOf(trip.conductorName))
        return nextStatus
    }

    suspend fun setTripStatus(trip: TripEntity, nextStatus: String): Result<String> {
        if (nextStatus == "Ongoing") {
            val activeConflict = tripDao.getAllTrips(trip.schoolId).firstOrNull {
                it.id != trip.id &&
                    it.busNumber.equals(trip.busNumber, ignoreCase = true) &&
                    it.status == "Ongoing"
            }
            if (activeConflict != null) {
                return Result.failure(
                    IllegalStateException("${trip.busNumber} already has active trip \"${activeConflict.name}\". Only one active trip per bus is allowed.")
                )
            }
        }
        tripDao.update(trip.copy(status = nextStatus))
        syncAssignmentsForNames(trip.schoolId, listOf(trip.busNumber), listOf(trip.conductorName))
        return Result.success(nextStatus)
    }

    suspend fun deleteTrip(tripId: Long, schoolId: String) {
        val existing = tripDao.getTripById(tripId, schoolId)
        tripDao.deleteById(tripId, schoolId)
        if (existing != null) {
            syncAssignmentsForNames(schoolId, listOf(existing.busNumber), listOf(existing.conductorName))
        }
    }

    private suspend fun syncAssignmentsForNames(
        schoolId: String,
        busNumbers: List<String>,
        conductorNames: List<String>
    ) {
        val allTrips = tripDao.getAllTrips(schoolId)
        fun pickPrimaryTrip(candidates: List<TripEntity>): TripEntity? {
            return candidates.firstOrNull { it.status == "Ongoing" }
                ?: candidates.firstOrNull { it.status == "Scheduled" }
        }

        busNumbers.distinct().filter { it.isNotBlank() }.forEach { busNum ->
            val bus = busDao.getBusByNumber(busNum, schoolId) ?: return@forEach
            val primary = pickPrimaryTrip(allTrips.filter { it.busNumber == busNum })
            if (primary != null) {
                busDao.update(
                    bus.copy(
                        currentTripName = primary.name,
                        currentTripType = primary.tripType,
                        conductorName = primary.conductorName
                    )
                )
            } else {
                busDao.update(
                    bus.copy(
                        currentTripName = "Unassigned",
                        conductorName = "Unassigned"
                    )
                )
            }
        }

        conductorNames.distinct().filter { it.isNotBlank() }.forEach { condName ->
            val conductor = conductorDao.getConductorByName(condName, schoolId) ?: return@forEach
            val primary = pickPrimaryTrip(allTrips.filter { it.conductorName == condName })
            conductorDao.update(
                conductor.copy(currentTrip = primary?.name ?: "Unassigned")
            )
        }
    }

    suspend fun markAlertRead(alert: AlertEntity) {
        if (!alert.isRead) {
            alertDao.update(alert.copy(isRead = true))
        }
    }

    suspend fun deleteAlert(alertId: Long, schoolId: String) {
        alertDao.deleteById(alertId, schoolId)
    }
}
