package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "buses")
data class BusEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: String,
    val busNumber: String,
    val registrationNumber: String,
    val status: String,
    val conductorName: String,
    val maintenanceStatus: String,
    val lastUpdatedBy: String,
    val currentTripName: String,
    val currentTripType: String,
    val boardedCount: Int,
    val capacityCount: Int,
    val etaText: String,
    val lastGpsTime: String,
    val mapXFraction: Float,
    val mapYFraction: Float
) {
    val boardedLabel: String
        get() = if (boardedCount < 0) "--" else boardedCount.toString()

    val shortNumber: String
        get() = busNumber.removePrefix("Bus ").trim()

    val isStaleGps: Boolean
        get() = status != "Online" || mapXFraction < 0
}

@Entity(tableName = "conductors")
data class ConductorEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: String,
    val fullName: String,
    val username: String,
    val phone: String,
    val status: String,
    val currentTrip: String,
    val previousTripsSerialized: String
) {
    @androidx.room.Ignore var displayNumber = id
    val conductorCode: String
        get() = "con-${displayNumber.toString().padStart(2, '0')}"

    val previousTrips: List<String>
        get() = previousTripsSerialized
            .split("|")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: String,
    val name: String,
    val tripType: String,
    val busNumber: String,
    val conductorName: String,
    val status: String,
    val scheduledTime: String,
    val activeRoute: String
) {
    @androidx.room.Ignore var displayNumber = id
}

@Entity(tableName = "trip_records")
data class TripRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: String,
    val date: String,
    val busShortNum: String,
    val tripName: String,
    val tripType: String,
    val startTime: String,
    val endTime: String,
    val duration: String,
    val status: String,
    val conductorName: String
)

@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val schoolId: String,
    val type: String,
    val priority: String,
    val busNumber: String,
    val tripName: String,
    val inactiveFor: String?,
    val timeText: String,
    val isRead: Boolean,
    val isAcknowledged: Boolean
)
