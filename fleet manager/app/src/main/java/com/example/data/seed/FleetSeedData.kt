package com.example.data.seed
import com.example.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import com.example.data.local.AlertEntity
import com.example.data.local.BusEntity
import com.example.data.local.ConductorEntity
import com.example.data.local.TripEntity
import com.example.data.local.TripRecordEntity

object FleetSeedData {
    var livePins by androidx.compose.runtime.mutableStateOf(emptyList<Pin>())
    var liveRoutes by androidx.compose.runtime.mutableStateOf(emptyMap<String,String>())
    var routesDirectory by androidx.compose.runtime.mutableStateOf(emptyList<RouteDirectoryEntry>())
    var roster by androidx.compose.runtime.mutableStateOf(emptyMap<String,List<BusStudentEntry>>())
    fun studentsForBus(busNumber:String)=roster[busNumber].orEmpty()
}

data class RouteStop(
    val order: Int,
    val stopName: String,
    val scheduledTime: String,
    val distanceFromStart: String
)

data class RouteDirectoryEntry(
    val id: String,
    val routeName: String,
    val busNumber: String,
    val tripType: String,
    val stopsCount: Int,
    val distanceKm: String,
    val estimatedDuration: String,
    val pathColorHex: Long,
    val stops: List<RouteStop>,
    val pathPoints: List<Pair<Float, Float>>,
    val displayCode: String = id,
    val routeMap: RouteMapData = RouteMapData()
)

data class BusStudentEntry(
    val id: String,
    val name: String,
    val grade: String,
    val stopName: String,
    val isBoarded: Boolean
)
