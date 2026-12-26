// Historical demo harness for the original screen suite only.
package com.example.data.seed

import com.example.data.local.AlertEntity
import com.example.data.local.BusEntity
import com.example.data.local.ConductorEntity
import com.example.data.local.TripEntity
import com.example.data.local.TripRecordEntity

data class RouteOption(val name: String, val meta: String)

object LegacyFleetFixture {
    const val DEFAULT_SCHOOL_ID = "SCH-204"

    val buses = listOf(
        BusEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            busNumber = "Bus 04",
            registrationNumber = "KA-01-F-4412",
            status = "Online",
            conductorName = "Suresh Nair",
            maintenanceStatus = "Ready",
            lastUpdatedBy = "fleet.admin",
            currentTripName = "Oakridge Express",
            currentTripType = "Pickup",
            boardedCount = 24,
            capacityCount = 28,
            etaText = "12 mins",
            lastGpsTime = "08:45 AM",
            mapXFraction = 54f / 360f,
            mapYFraction = 210f / 320f
        ),
        BusEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            busNumber = "Bus 08",
            registrationNumber = "KA-01-F-3309",
            status = "Inactive",
            conductorName = "Anil Verma",
            maintenanceStatus = "Ready",
            lastUpdatedBy = "fleet.admin",
            currentTripName = "Morning Pickup West",
            currentTripType = "Pickup",
            boardedCount = 18,
            capacityCount = 25,
            etaText = "ETA unavailable",
            lastGpsTime = "08:28 AM",
            mapXFraction = 245f / 360f,
            mapYFraction = 225f / 320f
        ),
        BusEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            busNumber = "Bus 11",
            registrationNumber = "KA-01-F-6104",
            status = "Offline",
            conductorName = "Unassigned",
            maintenanceStatus = "Under Maintenance",
            lastUpdatedBy = "fleet.admin",
            currentTripName = "North Loop Pickup",
            currentTripType = "Pickup",
            boardedCount = 14,
            capacityCount = 22,
            etaText = "ETA unavailable",
            lastGpsTime = "No GPS signal",
            mapXFraction = 75f / 360f,
            mapYFraction = 65f / 320f
        ),
        BusEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            busNumber = "Bus 14",
            registrationNumber = "KA-01-F-5120",
            status = "Online",
            conductorName = "Ramesh Kumar",
            maintenanceStatus = "Ready",
            lastUpdatedBy = "fleet.admin",
            currentTripName = "Eastgate Route A",
            currentTripType = "Pickup",
            boardedCount = 29,
            capacityCount = 30,
            etaText = "7 mins",
            lastGpsTime = "08:45 AM",
            mapXFraction = 265f / 360f,
            mapYFraction = 75f / 320f
        ),
        BusEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            busNumber = "Bus 19",
            registrationNumber = "KA-01-F-7721",
            status = "Online",
            conductorName = "Vikram Das",
            maintenanceStatus = "Ready",
            lastUpdatedBy = "fleet.admin",
            currentTripName = "South Park Shuttle",
            currentTripType = "Pickup",
            boardedCount = 16,
            capacityCount = 20,
            etaText = "18 mins",
            lastGpsTime = "08:44 AM",
            mapXFraction = 140f / 360f,
            mapYFraction = 45f / 320f
        )
    )

    val conductors = listOf(
        ConductorEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            fullName = "Suresh Nair",
            username = "suresh.nair",
            phone = "+91 98450 22104",
            status = "Active",
            currentTrip = "Oakridge Express",
            previousTripsSerialized = "Oakridge Evening (07 Dec)|Oakridge Express (06 Dec)"
        ),
        ConductorEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            fullName = "Ramesh Kumar",
            username = "ramesh.k",
            phone = "+91 98450 33812",
            status = "Active",
            currentTrip = "Unassigned",
            previousTripsSerialized = "Eastgate Route A (08 Dec)|Eastgate Evening (07 Dec)"
        ),
        ConductorEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            fullName = "Anil Verma",
            username = "anil.verma",
            phone = "+91 98450 77410",
            status = "Disabled",
            currentTrip = "Unassigned",
            previousTripsSerialized = "Morning Pickup West (05 Dec)"
        )
    )

    val trips = listOf(
        TripEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            name = "Oakridge Afternoon Drop",
            tripType = "Drop",
            busNumber = "Bus 14",
            conductorName = "Ramesh Kumar",
            status = "Scheduled",
            scheduledTime = "03:15 PM",
            activeRoute = "Oakridge Main Corridor"
        ),
        TripEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            name = "Oakridge Express",
            tripType = "Pickup",
            busNumber = "Bus 04",
            conductorName = "Suresh Nair",
            status = "Ongoing",
            scheduledTime = "07:30 AM",
            activeRoute = "Oakridge Main Corridor"
        ),
        TripEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            name = "Morning Pickup West",
            tripType = "Pickup",
            busNumber = "Bus 08",
            conductorName = "Anil Verma",
            status = "Ongoing",
            scheduledTime = "07:45 AM",
            activeRoute = "Alternate via Ring Road"
        ),
        TripEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            name = "Eastgate Route A",
            tripType = "Pickup",
            busNumber = "Bus 14",
            conductorName = "Ramesh Kumar",
            status = "Completed",
            scheduledTime = "07:20 AM",
            activeRoute = "Express Bypass Route"
        ),
        TripEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            name = "South Loop Early",
            tripType = "Drop",
            busNumber = "Bus 19",
            conductorName = "Vikram Das",
            status = "Cancelled",
            scheduledTime = "03:45 PM",
            activeRoute = "Oakridge Main Corridor"
        )
    )

    val records = listOf(
        TripRecordEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            date = "08 Dec 2026",
            busShortNum = "14",
            tripName = "Eastgate Route A",
            tripType = "Pickup",
            startTime = "07:05 AM",
            endTime = "07:52 AM",
            duration = "47 mins",
            status = "Completed",
            conductorName = "Ramesh Kumar"
        ),
        TripRecordEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            date = "08 Dec 2026",
            busShortNum = "08",
            tripName = "Morning Pickup West",
            tripType = "Pickup",
            startTime = "07:20 AM",
            endTime = "08:05 AM",
            duration = "45 mins",
            status = "Completed",
            conductorName = "Anil Verma"
        ),
        TripRecordEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            date = "07 Dec 2026",
            busShortNum = "04",
            tripName = "Oakridge Evening",
            tripType = "Drop",
            startTime = "03:30 PM",
            endTime = "04:22 PM",
            duration = "52 mins",
            status = "Completed",
            conductorName = "Suresh Nair"
        ),
        TripRecordEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            date = "07 Dec 2026",
            busShortNum = "14",
            tripName = "Eastgate Evening",
            tripType = "Drop",
            startTime = "03:35 PM",
            endTime = "04:18 PM",
            duration = "43 mins",
            status = "Completed",
            conductorName = "Ramesh Kumar"
        ),
        TripRecordEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            date = "07 Dec 2026",
            busShortNum = "19",
            tripName = "South Park Shuttle",
            tripType = "Pickup",
            startTime = "07:10 AM",
            endTime = "07:48 AM",
            duration = "38 mins",
            status = "Completed",
            conductorName = "Vikram Das"
        )
    )

    val alerts = listOf(
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "Bus Inactive",
            priority = "High",
            busNumber = "Bus 08",
            tripName = "Morning Pickup West",
            inactiveFor = "14 mins",
            timeText = "08:42 AM",
            isRead = false,
            isAcknowledged = false
        ),
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "GPS Problem",
            priority = "Medium",
            busNumber = "Bus 11",
            tripName = "North Loop Pickup",
            inactiveFor = null,
            timeText = "08:35 AM",
            isRead = false,
            isAcknowledged = false
        ),
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "Attendance Pending",
            priority = "Medium",
            busNumber = "Bus 04",
            tripName = "Oakridge Express",
            inactiveFor = null,
            timeText = "08:20 AM",
            isRead = true,
            isAcknowledged = false
        ),
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "Trip Started",
            priority = "Normal",
            busNumber = "Bus 04",
            tripName = "Oakridge Express",
            inactiveFor = null,
            timeText = "08:10 AM",
            isRead = true,
            isAcknowledged = true
        ),
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "Bus Reconnected",
            priority = "Normal",
            busNumber = "Bus 14",
            tripName = "Eastgate Route A",
            inactiveFor = null,
            timeText = "07:55 AM",
            isRead = true,
            isAcknowledged = true
        ),
        AlertEntity(
            schoolId = DEFAULT_SCHOOL_ID,
            type = "Trip Ended",
            priority = "Normal",
            busNumber = "Bus 14",
            tripName = "Eastgate Route A",
            inactiveFor = null,
            timeText = "07:52 AM",
            isRead = true,
            isAcknowledged = true
        )
    )

    val routeOptions = listOf(
        RouteOption("Oakridge Main Corridor", "8 stops • 14.2 km"),
        RouteOption("Alternate via Ring Road", "9 stops • 16.4 km"),
        RouteOption("Express Bypass Route", "6 stops • 12.8 km")
    )

    val routesDirectory = listOf(
        RouteDirectoryEntry(
            id = "RT-101",
            routeName = "Oakridge Main Corridor",
            busNumber = "Bus 04",
            tripType = "Pickup",
            stopsCount = 8,
            distanceKm = "14.2 km",
            estimatedDuration = "38 mins",
            pathColorHex = 0xFF1E6FA8,
            stops = listOf(
                RouteStop(1, "Cedar Meadows Gate", "07:25 AM", "0.0 km"),
                RouteStop(2, "Maple Avenue Crossing", "07:31 AM", "2.4 km"),
                RouteStop(3, "Silver Oak Apartments", "07:37 AM", "5.1 km"),
                RouteStop(4, "Central Park Plaza", "07:44 AM", "8.3 km"),
                RouteStop(5, "Greenview Circle", "07:50 AM", "10.6 km"),
                RouteStop(6, "Lakefront Junction", "07:54 AM", "12.0 km"),
                RouteStop(7, "Northgate Market", "07:58 AM", "13.1 km"),
                RouteStop(8, "Oakridge Public Campus", "08:03 AM", "14.2 km")
            ),
            pathPoints = listOf(
                0.10f to 0.86f,
                0.22f to 0.72f,
                0.34f to 0.62f,
                0.44f to 0.50f,
                0.51f to 0.44f
            )
        ),
        RouteDirectoryEntry(
            id = "RT-102",
            routeName = "Alternate via Ring Road",
            busNumber = "Bus 08",
            tripType = "Pickup",
            stopsCount = 9,
            distanceKm = "16.4 km",
            estimatedDuration = "44 mins",
            pathColorHex = 0xFFB35209,
            stops = listOf(
                RouteStop(1, "Westridge Phase II", "07:35 AM", "0.0 km"),
                RouteStop(2, "Ring Road Sector 4", "07:41 AM", "2.8 km"),
                RouteStop(3, "Horizon Tech Park", "07:47 AM", "5.5 km"),
                RouteStop(4, "Palm Grove Villas", "07:53 AM", "8.2 km"),
                RouteStop(5, "Kaveri Circle", "07:59 AM", "10.4 km"),
                RouteStop(6, "Crescent Library", "08:04 AM", "12.3 km"),
                RouteStop(7, "Pinehill Gardens", "08:09 AM", "14.1 km"),
                RouteStop(8, "South Avenue Stop", "08:14 AM", "15.5 km"),
                RouteStop(9, "Oakridge Public Campus", "08:19 AM", "16.4 km")
            ),
            pathPoints = listOf(
                0.78f to 0.82f,
                0.72f to 0.70f,
                0.64f to 0.58f,
                0.56f to 0.48f,
                0.51f to 0.44f
            )
        ),
        RouteDirectoryEntry(
            id = "RT-103",
            routeName = "Express Bypass Route",
            busNumber = "Bus 14",
            tripType = "Pickup",
            stopsCount = 6,
            distanceKm = "12.8 km",
            estimatedDuration = "29 mins",
            pathColorHex = 0xFF157F3D,
            stops = listOf(
                RouteStop(1, "Eastgate Terminal", "07:15 AM", "0.0 km"),
                RouteStop(2, "Bypass Junction", "07:22 AM", "3.4 km"),
                RouteStop(3, "Highland Towers", "07:28 AM", "6.2 km"),
                RouteStop(4, "Metro Link Station", "07:34 AM", "9.1 km"),
                RouteStop(5, "Academic Boulevard", "07:40 AM", "11.5 km"),
                RouteStop(6, "Oakridge Public Campus", "07:44 AM", "12.8 km")
            ),
            pathPoints = listOf(
                0.86f to 0.18f,
                0.74f to 0.24f,
                0.64f to 0.34f,
                0.56f to 0.40f,
                0.51f to 0.44f
            )
        ),
        RouteDirectoryEntry(
            id = "RT-104",
            routeName = "Oakridge Evening Corridor",
            busNumber = "Bus 19",
            tripType = "Drop",
            stopsCount = 7,
            distanceKm = "13.5 km",
            estimatedDuration = "36 mins",
            pathColorHex = 0xFF2878A5,
            stops = listOf(
                RouteStop(1, "Oakridge Public Campus", "03:20 PM", "0.0 km"),
                RouteStop(2, "South Park Gate", "03:27 PM", "2.6 km"),
                RouteStop(3, "Willow Street", "03:33 PM", "5.0 km"),
                RouteStop(4, "Riverbend Residency", "03:39 PM", "7.8 km"),
                RouteStop(5, "Beacon Square", "03:45 PM", "10.2 km"),
                RouteStop(6, "Orchard Enclave", "03:51 PM", "12.1 km"),
                RouteStop(7, "South Terminal", "03:56 PM", "13.5 km")
            ),
            pathPoints = listOf(
                0.51f to 0.44f,
                0.42f to 0.28f,
                0.34f to 0.16f,
                0.24f to 0.14f
            )
        )
    )

    fun sampleStudentsForBus(busNumber: String, boardedCount: Int): List<BusStudentEntry> {
        val samplePool = listOf(
            BusStudentEntry("STU-401", "Aarav Sharma", "Grade 5B", "Cedar Meadows Gate", true),
            BusStudentEntry("STU-402", "Meera Iyer", "Grade 3A", "Maple Avenue Crossing", true),
            BusStudentEntry("STU-403", "Rohan Kulkarni", "Grade 7C", "Silver Oak Apartments", true),
            BusStudentEntry("STU-404", "Diya Menon", "Grade 4A", "Central Park Plaza", true),
            BusStudentEntry("STU-405", "Kabir Patel", "Grade 6B", "Greenview Circle", boardedCount >= 18),
            BusStudentEntry("STU-406", "Ananya Rao", "Grade 2C", "Lakefront Junction", false)
        )
        return samplePool.mapIndexed { idx, s ->
            s.copy(
                id = "${busNumber.filter { it.isDigit() }.ifEmpty { "00" }}-${idx + 1}",
                isBoarded = idx < boardedCount && s.isBoarded
            )
        }
    }
}

