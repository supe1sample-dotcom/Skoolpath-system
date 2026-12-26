package com.example.data.model

import androidx.compose.runtime.Immutable

enum class TripDirection(val label: String) {
    PICKUP("Pickup"),
    DROP("Drop")
}

enum class StudentStatus(val label: String) {
    UNAVAILABLE("Unavailable"), NOT_PICKED_YET("Pending"),
    PICKED("Picked"),
    DROPPED("Dropped"),
    ABSENT("Absent")
}

enum class NotificationPrefKey(val key: String, val label: String) {
    BUS_STARTED("busStarted", "Bus Started"),
    BUS_NEAR_STOP("busNearStop", "Bus Near Stop"),
    PICKED("picked", "Picked"),
    DROPPED("dropped", "Dropped"),
    ABSENT("absent", "Absent")
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.find { it.key == key } ?: SYSTEM
    }
}

@Immutable
data class ChildBusInfo(
    val id: String,
    val name: String,
    val initials: String,
    val busCode: String,
    val plateNumber: String,
    val direction: TripDirection,
    val isRunning: Boolean,
    val conductorName: String,
    val conductorPhone: String? = null,
    val routeTime: String,
    val selectedStop: String?,
    val etaMinutes: Int?,
    val secondaryEtaMinutes: Int? = null,
    val studentStatus: StudentStatus,
    val statusTime: String,
    val statusClockTime: String? = null,
    val lastUpdatedLabel: String,
    val routeProgress: Float = 0.5f,
    val headingDegrees: Float = 0f,
    val template: String = "",
    val assignedStops: List<String> = emptyList(),
    val stops: List<BusStopMarker> = emptyList(),
    val location: String = "Unavailable",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val runningBusId: String? = null,
    val admissionNumber: String = "",
    val className: String = "",
    val section: String = "",
    val routeMap: com.example.RouteMapData = com.example.RouteMapData()
)

@Immutable
data class BusStopMarker(
    val name: String,
    val mapX: Float,
    val mapY: Float,
    val scheduledTime: String = "",
    val stopId: String = "", val latitude:Double=Double.NaN,val longitude:Double=Double.NaN,
    val baseEtaMinutes: Int = 8
)

@Immutable
data class AttendanceRecord(
    val date: String,
    val day: String,
    val pickedTime: String?,
    val droppedTime: String?,
    val tripId:String,val status:String,val isAbsent: Boolean
)

@Immutable
data class SafeRideNotification(
    val id: String,
    val prefKey: NotificationPrefKey,
    val type: String,
    val childName: String,
    val title: String,
    val message: String,
    val time: String,
    val childId: String,
    val isRead: Boolean
)

@Immutable
data class ChildNotificationPrefs(
    val busStarted: Boolean = true,
    val busNearStop: Boolean = true,
    val picked: Boolean = true,
    val dropped: Boolean = true,
    val absent: Boolean = true,
    val nearStopIntervalMinutes: Int = 5
) {
    fun isEnabled(key: NotificationPrefKey): Boolean = when (key) {
        NotificationPrefKey.BUS_STARTED -> busStarted
        NotificationPrefKey.BUS_NEAR_STOP -> busNearStop
        NotificationPrefKey.PICKED -> picked
        NotificationPrefKey.DROPPED -> dropped
        NotificationPrefKey.ABSENT -> absent
    }

    fun toggled(key: NotificationPrefKey): ChildNotificationPrefs = when (key) {
        NotificationPrefKey.BUS_STARTED -> copy(busStarted = !busStarted)
        NotificationPrefKey.BUS_NEAR_STOP -> copy(busNearStop = !busNearStop)
        NotificationPrefKey.PICKED -> copy(picked = !picked)
        NotificationPrefKey.DROPPED -> copy(dropped = !dropped)
        NotificationPrefKey.ABSENT -> copy(absent = !absent)
    }
}

