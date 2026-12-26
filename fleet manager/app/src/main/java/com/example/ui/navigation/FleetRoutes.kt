package com.example.ui.navigation

import android.net.Uri

enum class BottomNavTab(val route: String, val label: String) {
    Dashboard("dashboard", "Dashboard"),
    Map("map", "Map"),
    Records("records", "Records"),
    More("more", "More")
}

object FleetRoutes {
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val MAP_BASE = "map"
    const val MAP = "map?busNum={busNum}"
    const val RECORDS_BASE = "records"
    const val RECORDS = "records?busNum={busNum}&tripType={tripType}"
    const val MORE = "more"

    const val BUS_MANAGEMENT = "bus_management"
    const val BUS_DETAIL_BASE = "bus_detail"
    const val BUS_DETAIL = "bus_detail/{busId}"

    const val CONDUCTOR_MANAGEMENT = "conductor_management"
    const val VIEW_CONDUCTOR_BASE = "view_conductor"
    const val VIEW_CONDUCTOR = "view_conductor/{conductorId}"

    const val TRIP_MANAGEMENT_BASE = "trip_management"
    const val TRIP_MANAGEMENT = "trip_management?busNum={busNum}"
    const val ADD_TRIP_BASE = "add_trip"
    const val ADD_TRIP = "add_trip?presetBus={presetBus}"
    const val EDIT_TRIP_BASE = "edit_trip"
    const val EDIT_TRIP = "edit_trip/{tripId}"
    const val VIEW_TRIP_BASE = "view_trip"
    const val VIEW_TRIP = "view_trip/{tripId}"


    const val ALERTS = "alerts"
    const val SETTINGS = "settings"

    fun mapRoute(busNum: String? = null): String {
        return if (busNum.isNullOrBlank()) MAP_BASE
        else "$MAP_BASE?busNum=${Uri.encode(busNum)}"
    }

    fun recordsRoute(busNum: String? = null, tripType: String? = null): String {
        val params = buildList {
            if (!busNum.isNullOrBlank()) add("busNum=${Uri.encode(busNum)}")
            if (!tripType.isNullOrBlank()) add("tripType=${Uri.encode(tripType)}")
        }
        return if (params.isEmpty()) RECORDS_BASE else "$RECORDS_BASE?${params.joinToString("&")}"
    }

    fun busDetailRoute(busId: Long): String = "$BUS_DETAIL_BASE/$busId"
    fun viewConductorRoute(conductorId: Long): String = "$VIEW_CONDUCTOR_BASE/$conductorId"
    fun tripManagementRoute(busNum: String? = null): String {
        return if (busNum.isNullOrBlank()) TRIP_MANAGEMENT_BASE
        else "$TRIP_MANAGEMENT_BASE?busNum=${Uri.encode(busNum)}"
    }
    fun addTripRoute(presetBus: String? = null): String {
        return if (presetBus.isNullOrBlank()) ADD_TRIP_BASE
        else "$ADD_TRIP_BASE?presetBus=${Uri.encode(presetBus)}"
    }
    fun editTripRoute(tripId: Long): String = "$EDIT_TRIP_BASE/$tripId"
    fun viewTripRoute(tripId: Long): String = "$VIEW_TRIP_BASE/$tripId"
}
