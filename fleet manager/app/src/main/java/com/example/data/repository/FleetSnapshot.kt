package com.example.data.repository
import com.example.*

import com.example.data.*
import com.example.data.local.*
import com.example.data.seed.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

internal fun JSONObject.keyId() = UUID.fromString(getString("id")).mostSignificantBits and Long.MAX_VALUE
private fun JSONObject.label(key:String)=text(key).ifBlank { "--" }
private fun JSONObject.kind(key:String)=label(key).replaceFirstChar { it.uppercase() }
private fun JSONObject.bus()=label("school_bus_number").trim().let { label ->
    val digits = label.replace(Regex("(?i)^bus[ -]*"), "")
    when {
        label.isBlank() || label == "--" -> "--"
        digits.isNotEmpty() && digits.all { it.isDigit() } -> "Bus " + digits.padStart(2, '0')
        else -> "Bus " + label.removePrefix("Bus ")
    }
}
private fun JSONObject.eta():String {
    if (text("eta_availability") != "fresh") return "--"
    val seconds = text("remaining_seconds").toLongOrNull()?.takeIf { it >= 0 } ?: return "--"
    val minutes = seconds / 60 + if (seconds % 60 > 0) 1 else 0
    return if (minutes == 1L) "1 min" else "$minutes mins"
}

private fun schedule(value: String): String {
    if (!Regex("""(?:[01][0-9]|2[0-3]):[0-5][0-9](:[0-5][0-9](\.[0-9]+)?)?""").matches(value)) return "--"
    val hour = value.take(2).toInt()
    return String.format(Locale.US, "%02d:%s %s", (hour + 11) % 12 + 1, value.substring(3,5), if (hour < 12) "AM" else "PM")
}

internal class FleetSnapshot(val data:JSONObject, private val live:List<JSONObject>, history:List<JSONObject>,
    private val number: ((String, String, String) -> Long)? = null) {
    private val actor=data.getJSONObject("actor")
    private val school=data.getJSONObject("school")
    private val sid=school.getString("id")
    private val users=data.rows("users").associateBy { it.text("id") }
    private val manager=users[actor.text("userId")]
    val profile=SessionState(true,sid,school.label("school_name"),manager?.label("full_name") ?: "Fleet Manager",
        managerCode = manager?.text("display_code").orEmpty(),
        schoolDisplayCode = school.text("display_code").removePrefix("sch-")
            .takeIf { it.isNotBlank() && it.all(Char::isDigit) }?.padStart(5, '0') ?: "--",
        schoolCode = school.label("school_code"), refreshedAt = SimpleDateFormat("hh:mm a", Locale.US).apply {
            timeZone = TimeZone.getTimeZone(school.text("timezone").ifBlank { "Asia/Kolkata" })
        }.format(Date()))
    private val utc=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss",Locale.US).apply { timeZone=TimeZone.getTimeZone("UTC") }
    private fun instant(value:String)=runCatching { utc.parse(value.take(19)) }.getOrNull()
    private fun format(value:String,pattern:String)=instant(value)?.let {
        SimpleDateFormat(pattern,Locale.US).apply { timeZone=TimeZone.getTimeZone(school.text("timezone").ifBlank { "Asia/Kolkata" }) }.format(it)
    } ?: "--"
    private val active=data.rows("trip_sessions").filter { it.text("status")=="ongoing" }
    private val templates=data.rows("trip_templates")
    private val fleet=data.rows("buses").associateBy { it.text("id") }
    private val stops=data.rows("stops").associateBy { it.text("id") }
    private val students=data.rows("students").associateBy { it.text("id") }
    private val attendance=data.rows("attendance").groupBy { it.text("trip_session_id") }
    private val positions=live.associateBy { it.text("id") }
    private fun axis(key:String): (JSONObject?)->Float {
        val points=(live+stops.values).map { it.optDouble(key) }.filter { it.isFinite() }
        val low=points.minOrNull() ?: 0.0
        val span=(points.maxOrNull() ?: low)-low
        return { row -> if(row==null || !row.optDouble(key).isFinite()) -1f else if(span==0.0) .5f else (.1+.75*(row.optDouble(key)-low)/span).toFloat() }
    }
    private val x=axis("longitude")
    private val y=axis("latitude")
    private val sessions = data.rows("trip_sessions")
    private fun schoolDay(t: JSONObject) = format(t.text("started_at"), "yyyy-MM-dd")
    private val missedPickups = sessions.filter {
        it.text("trip_type_snapshot") == "pickup" && schoolDay(it) != "--"
    }.flatMap { t ->
        attendance[t.text("id")].orEmpty().filter { it.text("status") == "absent" }
            .map { schoolDay(t) to it.text("student_id") }
    }.toSet()
    // Keep completed rosters separate from active-trip and GPS calculations.
    val roster = sessions.filter { it.text("status") in setOf("ongoing", "completed") }
        .groupBy { it.text("bus_id") }.values.map { group ->
            group.firstOrNull { it.text("status") == "ongoing" } ?: group.maxBy { it.text("started_at") }
        }.associate { t ->
        fleet[t.text("bus_id")]?.bus().orEmpty() to attendance[t.text("id")].orEmpty().mapNotNull { a ->
            val status = if (t.text("trip_type_snapshot") == "drop" &&
                (schoolDay(t) to a.text("student_id")) in missedPickups) "Absent" else a.kind("status")
            students[a.text("student_id")]?.let {
                BusStudentEntry(it.label("admission_number"), it.label("full_name"), it.label("class_name"), status, status == "Boarded")
            }
        }
    }
    val buses=fleet.map { (id,b) ->
        val l=positions[id]
        val trip=active.find { it.text("bus_id")==id }
        val now=Date()
        val crew=data.rows("bus_staff_assignments").filter {
            it.text("bus_id")==id && it.text("staff_role")=="conductor" && it.optBoolean("is_active") &&
            instant(it.text("assigned_from"))?.after(now)!=true && instant(it.text("assigned_until"))?.after(now)!=false
        }.mapNotNull { users[it.text("user_id")]?.text("full_name") }.joinToString()
        val eta=l?.optJSONObject("school_eta")?.eta() ?: "--"
        val gps = format(l?.text("last_location_at").orEmpty(), "hh:mm a")
        BusEntity(b.keyId(),sid,b.bus(),b.label("registration_number"),when {
            !b.optBoolean("is_active")->"Inactive"
            l?.text("connection_status")=="online"->"Online"
            l?.text("connection_status")=="offline"->"Offline"
            else->"--"
        },crew.ifBlank { "--" },"--","Server",trip?.label("trip_name_snapshot") ?: "--",trip?.kind("trip_type_snapshot") ?: "--",
        attendance[trip?.text("id")]?.count { it.text("status")=="boarded" } ?: -1,b.optInt("capacity"),eta,gps,
        if(y(l)<0 || l?.optBoolean("tracking_available")!=true) -1f else x(l),if(y(l)<0) -1f else 1-y(l))
    }
    val conductors=users.values.filter { it.text("role")=="conductor" }.mapIndexed { index, u ->
        val id=u.text("id")
        ConductorEntity(u.keyId(),sid,u.label("full_name"),u.label("display_code"),u.label("phone_number"),if(u.optBoolean("is_active")) "Active" else "Inactive",
            active.find { it.text("started_by_user_id")==id }?.label("trip_name_snapshot") ?: "--",
            history.filter { it.text("started_by_user_id")==id }.joinToString("|") { it.label("trip_name_snapshot") }).apply {
                displayNumber = u.text("display_code").removePrefix("con-").toLongOrNull()
                    ?: number?.invoke(sid, "conductor", u.text("id")) ?: index + 1L
            }
    }
    val livePins=buildList {
        school.point()?.let { add(Pin("School",it)) }
        buses.forEach { bus ->
            val row=live.find { it.keyId()==bus.id }
            row?.point()?.let {
                val fresh = row.optBoolean("tracking_available") && bus.status=="Online"
                add(Pin(bus.busNumber+" · "+(if(fresh) bus.status else "Last known"),it,bus.id.toString(),true,fresh))
            }
        }
    }
    val liveRoutes=active.associate { t -> fleet[t.text("bus_id")]?.keyId().toString() to t.text("route_id") }
    val routes=data.rows("routes").mapIndexed { index, r ->
        val ordered=data.rows("route_stops").filter { it.text("route_id")==r.text("id") && it.optBoolean("is_active",true) }.sortedBy { it.optInt("stop_sequence") }
        val path=ordered.mapNotNull { stops[it.text("stop_id")] }.filter { x(it)>=0 && y(it)>=0 }.map { x(it) to 1-y(it) }
        val list=ordered.map {
            RouteStop(it.optInt("stop_sequence"),stops[it.text("stop_id")]?.label("stop_name") ?: "--","--","--")
        }
        val assigned=templates.filter { it.text("route_id")==r.text("id") && it.optBoolean("route_recorded",true) }
        RouteDirectoryEntry(r.text("id"),r.label("route_name"),assigned.mapNotNull { fleet[it.text("bus_id")]?.bus() }.distinct().joinToString().ifBlank { "--" },
            assigned.map { it.kind("trip_type") }.distinct().joinToString().ifBlank { "--" },list.size,r.optDouble("distance_m").takeIf { it.isFinite() }?.let { "%.1f km".format(it/1000) } ?: "--","--",0xff397acaL,list,path,
            "RT-" + (number?.invoke(sid, "route", r.text("id")) ?: index + 101L),
            RouteMapData(r.routeLine(),ordered.mapNotNull { link ->
                val stop=stops[link.text("stop_id")] ?: return@mapNotNull null
                stop.point()?.let { Pin(link.optInt("stop_sequence").toString()+". "+stop.label("stop_name"),it) }
            }))
    }
    val trips=templates.mapIndexed { index, t ->
        TripEntity(t.keyId(),sid,t.label("trip_name"),t.kind("trip_type"),fleet[t.text("bus_id")]?.bus() ?: "--",
            users[t.text("conductor_user_id")]?.label("full_name") ?: "--", when {
                active.any { it.text("trip_template_id")==t.text("id") }->"Ongoing"
                t.optBoolean("is_active")->"Scheduled"
                else->"Inactive"
            },schedule(t.text("scheduled_departure_time")),t.text("route_id").takeIf { t.optBoolean("route_recorded",true) }.orEmpty()).apply {
                displayNumber = t.text("display_code").removePrefix("trp-").toLongOrNull()
                    ?: number?.invoke(sid, "trip", t.text("id")) ?: index + 1L
            }
    }
    val records=history.distinctBy { it.text("id") }.map { t ->
        val r=t.optJSONObject("resource_snapshot") ?: JSONObject()
        val total=t.optJSONObject("attendance_totals")?.let { a ->
            listOf("total","boarded","deboarded","pending","absent").joinToString { "$it "+a.label(it) }
        } ?: "Attendance unavailable"
        TripRecordEntity(t.keyId(),sid,format(t.text("started_at"),"dd MMM yyyy"),r.bus().removePrefix("Bus "),t.label("trip_name_snapshot"),t.kind("trip_type_snapshot"),
            format(t.text("started_at"),"hh:mm a"),format(t.text("ended_at"),"hh:mm a"),t.text("duration_seconds").toLongOrNull()?.let { "$it s" } ?: "--",total,
            r.text("conductor_name").ifBlank { r.label("started_by_name") })
    }
    val alerts=data.rows("notifications").map { n ->
        AlertEntity(n.keyId(),sid,n.label("title"),n.label("priority"),n.label("message"),n.label("notification_type"),null,n.label("created_at"),!n.isNull("read_at"),false)
    }
}
