package com.example

import android.content.Context
import com.example.data.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private class MemorySession:SessionPersistence {
    var current:JSONObject?=null
    override fun read()=current
    override fun save(value:JSONObject?){ current=value }
}

/** Test-only transport. All queue and repository behavior runs through the production classes. */
internal class ConductorFixture(context:Context):BackendApi(context,MemorySession()){
    val password=UUID.randomUUID().toString()
    var offline=false
    var template="trip-morning-pickup"
    val events=mutableListOf<JSONObject>()
    val actor=JSONObject().put("userId","EMP-BUS-042").put("schoolId","SCH-OAK-01").put("role","conductor")
    val roster=(1..14).map { i->JSONObject().put("id","STU-"+(1000+i)).put("full_name","Student "+i) }
    val attendance=roster.map { JSONObject().put("trip_session_id","run").put("student_id",it.text("id")).put("status","pending").put("version",0) }
    val runs=mutableListOf(JSONObject().put("id","run").put("trip_template_id",template).put("status","ongoing").put("started_at","2026-01-01"))
    override suspend fun request(path:String,method:String,body:JSONObject?):Any {
        if(offline)throw java.io.IOException("Disconnected")
        if(path=="/auth/login"){
            if(body?.text("password")!=password || body.text("staff_code")!="con-42" || body.has("email"))
                throw ApiFailure(401,"Invalid credentials")
            return JSONObject().put("user_id","EMP-BUS-042").put("school_id","SCH-OAK-01")
                .put("role","conductor").put("expires_at","2099-01-01T00:00:00.000Z")
        }
        check(signedIn)
        return when(path){
            "/me/features"->JSONObject().apply {
                for(k in listOf("conductor.attendanceAccess","attendance.busAppMarking","attendance.markBoarded","attendance.markAbsent","attendance.editAttendance","attendance.undoAttendance","conductor.attendanceCorrections"))put(k,true)
            }
            "/me/snapshot"->JSONObject().put("actor",actor).put("school",JSONObject().put("school_name","Test"))
                .put("users",JSONArray().put(JSONObject().put("id","EMP-BUS-042").put("display_code","con-42").put("full_name","Test Conductor")))
                .put("buses",JSONArray().put(JSONObject().put("id","bus").put("school_bus_number","BUS-14")))
                .put("trip_sessions",JSONArray(runs)).put("students",JSONArray(roster)).put("attendance",JSONArray(attendance))
                .put("trip_templates",JSONArray(listOf("trip-morning-pickup","trip-afternoon-drop").map{JSONObject().put("id",it).put("route_recorded",true).put("trip_type","pickup").put("bus_id","bus").put("trip_name",if(it==template)"Morning Pickup" else "Afternoon Drop")}))
            "/trips"->{
                if(runs.any{it.text("status")=="ongoing"})throw ApiFailure(409,"Already running")
                template=body!!.text("trip_template_id")
                JSONObject().put("id","next").put("status","ongoing").put("trip_template_id",template).also{runs.add(it)}
            }
            "/trips/run/end"->runs.first().put("status","completed").put("ended_at","2026-01-02")
            "/sync"->JSONObject().put("results",JSONArray(body!!.rows("events").map { event->
                check(!event.has("student_name")&&!event.has("created_at"))
                val row=attendance.first{it.text("student_id")==event.text("student_id")}
                check(row.optInt("version")==event.getInt("expected_version"))
                if(event.text("action")=="undo")check(event.text("undo_of_client_event_id")==events.last().eventId())
                events.add(event)
                row.put("version",events.size).put("status",if(event.text("action")=="undo")"pending" else event.text("action").removePrefix("mark_"))
                JSONObject().put("id",event.eventId()).put("outcome","applied").put("ok",true)
            }))
            "/auth/logout"->JSONObject()
            else->error("Unexpected path $path")
        }
    }
}


