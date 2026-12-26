package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey val id: String,
    val schoolId: String,
    val conductorId: String,
    val busNumber: String,
    val name: String,
    val type: String, // "Pickup" | "Drop"
    val status: String, // "Running" | "Not Started" | "Completed"
    val startedAt: String?,
    val endedAt: String?,
    val pathId: String,
    val displayOrder: Int
)

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val schoolId: String,
    val admissionNo: String,
    val name: String,
    val stopId: Int,
    val orderIndex: Int
)

@Entity(
    tableName = "attendance_records",
    primaryKeys = ["tripId", "studentId"]
)
data class AttendanceEntity(
    val tripId: String,
    val studentId: String,
    val schoolId: String,
    val status: String, // "Pending" | "Boarded" | "Deboarded" | "Absent"
    val capturedTime: String?,
    val updatedAtMillis: Long
)

@Entity(tableName = "sync_events")
data class SyncEventEntity(
    @PrimaryKey val id: String,
    val idempotencyKey: String,
    val tripId: String,
    val studentId: String?,
    val studentName: String,
    val action: String,
    val timestamp: String,
    val synced: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "trip_logs")
data class TripLogEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val tripName: String,
    val tripType: String, // "Boarding" | "Deboarding"
    val dayGroup: String, // "Today" | "Yesterday" | "This Week"
    val dateLabel: String,
    val action: String, // "Started" | "Ended"
    val time: String,
    val createdAtMillis: Long
)

@Entity(tableName = "route_paths")
data class RoutePathEntity(
    @PrimaryKey val id: String,
    val name: String,
    val stops: String,
    val distance: String,
    val startLabel: String,
    val midLabel: String,
    val endLabel: String,
    val variantIndex: Int
)
