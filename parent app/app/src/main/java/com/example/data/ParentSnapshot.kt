package com.example.data
import com.example.*

import com.example.data.model.*
import com.example.ui.viewmodel.SafeRideUiState
import org.json.JSONObject

private class CardTimes(zoneId: String) {
    private val parser = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", java.util.Locale.US)
    private val clock = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.US)
    private val date = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.US)
    private val weekday = java.text.SimpleDateFormat("EEEE", java.util.Locale.US)
    init {
        val zone = java.util.TimeZone.getTimeZone(zoneId.ifBlank { "Asia/Kolkata" })
        listOf(clock, date, weekday).forEach { it.timeZone = zone }
    }
    private val today = date.format(java.util.Date())

    private fun parse(value: String) = runCatching {
        parser.parse(value.replace(Regex("[.][0-9]+"), ""))
    }.getOrNull()

    fun time(value: String) = parse(value)?.let { clock.format(it) }
    fun day(value: String): Pair<String, String> {
        val instant = parse(value) ?: return "Date unavailable" to ""
        val label = date.format(instant)
        return label to if (label == today) "Today" else weekday.format(instant)
    }
}

private fun initials(name: String) = name.split(" ").filter { it.isNotBlank() }
    .take(2).joinToString("") { it.take(1).uppercase() }

internal fun statusOf(value:String?)=when(value){
    "boarded"->StudentStatus.PICKED
    "deboarded"->StudentStatus.DROPPED
    "absent"->StudentStatus.ABSENT
    "pending"->StudentStatus.NOT_PICKED_YET
    else->StudentStatus.UNAVAILABLE
}
internal fun JSONObject.linked()=rows("students").filter { s->
    s.optBoolean("is_active") && rows("parent_student_links").any {
        it.str("student_id")==s.str("id") && it.optBoolean("is_active") &&
        it.str("verification_status")=="verified" && it.str("parent_user_id")==getJSONObject("actor").str("userId")
    }
}
internal fun JSONObject.projectParent(features:Map<String,JSONObject>):SafeRideUiState {
    val actor=getJSONObject("actor")
    require(actor.str("role")=="parent")
    fun find(table:String,id:String?)=rows(table).find { it.str("id")==id }
    val times = CardTimes(getJSONObject("school").str("timezone"))
    val parent = find("users", actor.str("userId"))
    val parentName = parent?.str("full_name").orEmpty().trim()
    val history=mutableMapOf<String,List<AttendanceRecord>>()
    val prefs=mutableMapOf<String,ChildNotificationPrefs>()
    val children=linked().map { s->
        val id=s.getString("id")
        val flags=features.getValue(id)
        fun allowed(vararg keys:String)=keys.all { flags.optBoolean(it,true) }
        fun own(table:String)=rows(table).filter { it.str("student_id")==id }
        val records=own("attendance").mapNotNull { a->
            find("trip_sessions",a.str("trip_session_id"))?.let { a to it }
        }.sortedByDescending { it.second.str("started_at") }
        val absentDays = records.filter { (a,t) ->
            t.str("trip_type_snapshot") == "pickup" && a.str("status") == "absent"
        }.map { times.day(it.second.str("started_at")).first }.filterNot { it == "Date unavailable" }.toSet()
        fun hiddenDrop(t: JSONObject) = t.str("trip_type_snapshot") == "drop" &&
            times.day(t.str("started_at")).first in absentDays
        history[id]=records.filterNot { hiddenDrop(it.second) }.map { (a,t)->
            val (date, day) = times.day(t.str("started_at"))
            AttendanceRecord(date, listOf(day, t.str("trip_name_snapshot")).filter { it.isNotBlank() }.joinToString(" · "),
                times.time(a.str("boarded_time")),times.time(a.str("deboarded_time")),t.getString("id"),a.str("status"),a.str("status")=="absent")
        }
        val current=records.firstOrNull { it.second.str("status")=="ongoing" }
        val trip=current?.second
        val assignments=own("student_trip_assignments").filter { it.optBoolean("is_active") }.sortedBy { it.str("trip_template_id") }
        val assignedStops=if (!allowed("parentApp.busDetails")) emptyList() else assignments.mapNotNull { a ->
            val t=find("trip_templates",a.str("trip_template_id"))?.takeIf { it.optBoolean("is_active",true) }
                ?:return@mapNotNull null
            val link=find("route_stops",a.str("assigned_route_stop_id"))?.takeIf {
                t.optBoolean("route_recorded",true) && it.optBoolean("is_active") &&
                    it.str("route_id").isNotBlank() && it.str("route_id")==t.str("route_id")
            }
            val name=link?.let { find("stops",it.str("stop_id"))?.str("stop_name") }
            t.str("trip_name")+" · "+(name?:"Stop unavailable")
        }
        val template=trip?.str("trip_template_id") ?: assignments.firstOrNull()?.str("trip_template_id").orEmpty()
        val assignment=assignments.find { it.str("trip_template_id")==template }
        val plan=find("trip_templates",template)
        val bus=find("buses",trip?.str("bus_id")?:plan?.str("bus_id"))?.takeIf { allowed("parentApp.busDetails") }
        val route=trip?.str("route_id") ?: plan?.takeIf {
            it.optBoolean("is_active",true) && it.optBoolean("route_recorded",true)
        }?.str("route_id")
        val points=rows("route_stops").filter { it.str("route_id")==route && it.optBoolean("is_active") }
            .sortedBy { it.optInt("stop_sequence") }.mapNotNull { r->find("stops",r.str("stop_id"))?.let { r to it } }
        val selected=own("parent_stop_selections").find { it.str("trip_template_id")==template }?.str("route_stop_id")
            ?.takeIf { selection -> points.any { it.first.str("id")==selection } }
            ?:assignment?.str("assigned_route_stop_id")?.takeIf { assigned -> points.any { it.first.str("id")==assigned } }
        val canTrack=allowed("liveGps.parentLiveTracking","parentApp.liveTracking")
        val stops=points.mapIndexed { index,(r,p)->
            BusStopMarker((index+1).toString()+". "+p.str("stop_name"),0.5f,(index+1f)/(points.size+1f),stopId=r.str("id"),
                latitude=if(canTrack)p.optDouble("latitude") else Double.NaN,
                longitude=if(canTrack)p.optDouble("longitude") else Double.NaN)
        }
        val live=rows("bus_live_state").find { trip!=null && it.str("active_trip_session_id")==trip.str("id") &&
            it.str("bus_id")==trip.str("bus_id") && canTrack }
        val fresh=live?.str("location_freshness")=="fresh" && live.str("connection_status")=="online"
        val eta=rows("trip_stop_eta").find { trip!=null && it.str("trip_session_id")==trip.str("id") &&
            it.str("route_stop_id")==selected && it.str("eta_availability")=="fresh" && it.optInt("remaining_seconds",-1)>=0 &&
            allowed("eta.parentEta","parentApp.etaVisibility") && (live==null || fresh) }
        val name=s.str("full_name").trim()
        // Use completed attendance for the status only. Tracking still requires an ongoing session.
        val displayed = current ?: records.firstOrNull { it.second.str("status") == "completed" }
        val event = if (displayed != null && hiddenDrop(displayed.second)) {
            records.firstOrNull { (a,t) -> t.str("trip_type_snapshot") == "pickup" &&
                a.str("status") == "absent" && times.day(t.str("started_at")) == times.day(displayed.second.str("started_at")) }?.first
        } else displayed?.first
        val status = statusOf(event?.str("status"))
        val eventTime = when (status) {
            StudentStatus.PICKED -> times.time(event?.str("boarded_time").orEmpty())
            StudentStatus.DROPPED -> times.time(event?.str("deboarded_time").orEmpty())
            else -> null
        }
        val caption = when (status) {
            StudentStatus.PICKED -> if (eventTime == null) "Pickup" else "Picked up at"
            StudentStatus.DROPPED -> if (eventTime == null) "Drop" else "Dropped off at"
            StudentStatus.ABSENT -> "Absent"
            StudentStatus.NOT_PICKED_YET -> if (trip?.str("trip_type_snapshot") == "drop") "Awaiting drop" else "Awaiting pickup"
            else -> "Unavailable"
        }
        val tripLabel = trip?.str("trip_name_snapshot") ?: plan?.str("trip_name") ?: "No assignment"
        if(allowed("parentApp.notifications")){
            val p=own("notification_preferences").firstOrNull()?:JSONObject()
            prefs[id]=ChildNotificationPrefs(p.optBoolean("bus_started_enabled",true),p.optBoolean("bus_near_stop_enabled",true),
                p.optBoolean("picked_enabled",true),p.optBoolean("dropped_enabled",true),p.optBoolean("absent_enabled",true),p.optInt("near_stop_minutes",5))
        }
        ChildBusInfo(id,name,initials(name),bus?.str("school_bus_number")?.let(::displayBus) ?: "--",
            bus?.str("registration_number")?.ifBlank { "--" } ?: "--",if((trip?.str("trip_type_snapshot")?:plan?.str("trip_type"))=="drop")TripDirection.DROP else TripDirection.PICKUP,
            trip!=null,"Unavailable",routeTime=listOfNotNull(tripLabel, times.time(trip?.str("started_at").orEmpty())).joinToString(" • "),
            runningBusId=trip?.str("bus_id")?.ifBlank { null },
            selectedStop=stops.find { it.stopId==selected }?.name,etaMinutes=eta?.let { (it.getInt("remaining_seconds")+59)/60 },
            studentStatus=status,statusTime=caption,statusClockTime=eventTime,
            lastUpdatedLabel=eta?.let { times.time(it.str("calculated_at")) }?:"ETA unavailable",
            template=template,assignedStops=assignedStops,stops=stops,admissionNumber=s.str("admission_number"),
            className=s.str("class_name"), section=s.str("section"),
            routeMap=if(!canTrack) RouteMapData() else RouteMapData(find("routes",route).routeLine(), buildList {
                optJSONObject("school")?.point()?.let { add(Pin("School",it)) }
                stops.forEach { stop -> mapPoint(stop.latitude,stop.longitude)?.let { add(Pin(stop.name,it,stop.name)) } }
                live?.point()?.let { add(Pin(if(fresh) "Bus" else "Last known bus position",it,"bus",true,fresh)) }
            }),
            location=live?.let { listOf(it.str("connection_status"),it.str("location_freshness"),times.time(it.str("last_location_at")).orEmpty()).filter(String::isNotBlank).joinToString(" · ") }?:"Tracking unavailable",
            latitude=live?.optDouble("latitude")?.takeIf { fresh && it in -90.0..90.0 },
            longitude=live?.optDouble("longitude")?.takeIf { fresh && it in -180.0..180.0 })
    }
    val alerts=rows("notifications").mapNotNull { n->
        val child=children.find { it.id==n.str("student_id") && it.id in prefs }?:return@mapNotNull null
        if(n.str("recipient_user_id")!=actor.str("userId"))return@mapNotNull null
        val type=n.str("notification_type")
        val key=NotificationPrefKey.entries.find { it.name.equals(type,true) }?:return@mapNotNull null
        SafeRideNotification(n.str("id"),key,type,child.name,n.str("title"),n.str("message"),n.str("created_at"),child.id,!n.isNull("read_at"))
    }
    val first=children.firstOrNull()?.id.orEmpty()
    return SafeRideUiState(first,first,children=children,notifications=alerts,prefsByChild=prefs,attendanceByChild=history,
        isSignedOut=false,school=getJSONObject("school").str("school_code"),parentName=parentName,parentInitials=initials(parentName),parentPhone=parent?.str("phone_number").orEmpty())
}



internal fun displayBus(raw: String): String {
    val value = raw.trim()
    val digits = value.replace(Regex("(?i)^bus[ -]*"), "")
    return when {
        value.isBlank() -> "--"
        digits.isNotEmpty() && digits.all { it.isDigit() } -> "BUS-" + digits.padStart(2, '0')
        else -> value
    }
}
