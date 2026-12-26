package com.example

import com.example.data.*
import com.example.data.model.*
import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.ServerSocket
import java.net.InetAddress
import java.util.UUID
import kotlinx.coroutines.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36])
class ParentIntegrationTest {
    private fun fixture()=JSONObject("""{
        "actor":{"role":"parent","userId":"p"},"school":{"school_code":"S"},
        "students":[{"id":"a","is_active":true},{"id":"b","is_active":true},{"id":"x","is_active":true}],
        "parent_student_links":[{"student_id":"a","is_active":true,"parent_user_id":"p","verification_status":"verified"},
        {"student_id":"b","is_active":true,"parent_user_id":"p","verification_status":"verified"}],
        "attendance":[{"student_id":"a","trip_session_id":"old","status":"absent"},{"student_id":"a","trip_session_id":"t","status":"boarded"},
        {"student_id":"b","trip_session_id":"t","status":"pending"}],
        "trip_sessions":[{"id":"old","status":"completed"},{"id":"t","status":"ongoing","bus_id":"bus","trip_template_id":"tt","route_id":"r"}],
        "bus_live_state":[{"active_trip_session_id":"t","bus_id":"bus","latitude":"17.2","longitude":"80.5","connection_status":"online","location_freshness":"fresh"}],
        "parent_stop_selections":[{"student_id":"a","trip_template_id":"tt","route_stop_id":"s"}],
        "route_stops":[{"route_id":"r","is_active":true,"id":"s","stop_id":"z"}],"stops":[{"id":"z","stop_name":"North"}],
        "trip_stop_eta":[{"trip_session_id":"t","route_stop_id":"s","eta_availability":"fresh","remaining_seconds":61}],
        "notifications":[{"recipient_user_id":"p","student_id":"a","notification_type":"picked","id":"n"},{"recipient_user_id":"other","student_id":"a","notification_type":"absent"}],
        "notification_preferences":[{"student_id":"b","picked_enabled":false}]
    }""")
    private val flags=mapOf("a" to JSONObject(),"b" to JSONObject().put("parentApp.liveTracking",false))
    @Test fun assignmentsAreScopedToTheChildAndRecordedTemplate() {
        val data=fixture()
            .put("trip_templates",org.json.JSONArray("""[
                {"id":"tt","trip_name":"Pickup","route_id":"r","route_recorded":true},
                {"id":"other","trip_name":"Drop","route_id":"r2","route_recorded":true}]"""))
            .put("student_trip_assignments",org.json.JSONArray("""[
                {"student_id":"a","is_active":true,"trip_template_id":"other","assigned_route_stop_id":"s"},
                {"student_id":"a","is_active":true,"trip_template_id":"tt","assigned_route_stop_id":"s"}]"""))
        val result=data.projectParent(flags)
        assertEquals(listOf("Drop · Stop unavailable","Pickup · North"),result.getChild("a")!!.assignedStops)
        assertTrue(result.getChild("b")!!.assignedStops.isEmpty())
    }

    @Test fun unrecordedTemplateDoesNotOfferLegacyStopsBeforeTravel() {
        val data=fixture().put("attendance",org.json.JSONArray())
            .put("trip_templates",org.json.JSONArray("""[{"id":"tt","route_id":"r","route_recorded":false}]"""))
            .put("student_trip_assignments",org.json.JSONArray("""[{"student_id":"a","is_active":true,"trip_template_id":"tt","assigned_route_stop_id":"s"}]"""))
        val child=data.projectParent(flags).getChild("a")!!
        assertTrue(child.stops.isEmpty())
        assertNull(child.selectedStop)
    }
    @Test fun staleSelectionFallsBackOnlyToThisChildAndTrip() {
        val data=fixture().put("student_trip_assignments",org.json.JSONArray("""[
            {"student_id":"a","is_active":true,"trip_template_id":"other","assigned_route_stop_id":"wrong"},
            {"student_id":"a","is_active":true,"trip_template_id":"tt","assigned_route_stop_id":"s"}]"""))
        data.getJSONArray("parent_stop_selections").getJSONObject(0).put("route_stop_id","old")
        val result=data.projectParent(flags)
        assertEquals("1. North",result.getChild("a")!!.selectedStop)
        assertNull(result.getChild("b")!!.selectedStop)
    }
    @Test fun completedStatusSurvivesWithoutLiveLocation() {
        val data = fixture()
        data.getJSONArray("students").getJSONObject(0).put("class_name","5").put("section","A")
        val trips = data.getJSONArray("trip_sessions")
        trips.getJSONObject(0).put("started_at","2026-12-14T04:42:00Z").put("trip_type_snapshot","pickup")
        trips.getJSONObject(1).put("started_at","2026-12-14T09:40:00Z").put("trip_type_snapshot","drop").put("status","completed")
        data.getJSONArray("attendance").getJSONObject(1).put("status","deboarded")
        val absent = data.projectParent(flags)
        assertEquals(StudentStatus.ABSENT, absent.getChild("a")!!.studentStatus)
        assertEquals(1, absent.attendanceByChild.getValue("a").size)
        data.getJSONArray("attendance").getJSONObject(0).put("status","boarded")
        val child = data.projectParent(flags).getChild("a")!!
        assertEquals(StudentStatus.DROPPED, child.studentStatus)
        assertEquals("5", child.className)
        assertEquals("A", child.section)
        assertFalse(child.isRunning)
        assertNull(child.latitude)
    }
    @Test fun sharedRouteDoesNotExposeGeometryToDisabledSibling(){
        val data=fixture().put("routes",org.json.JSONArray("""[{"id":"r","geometry":{"type":"LineString","coordinates":[[80,17],[81,18]]}}]"""))
        data.getJSONArray("stops").getJSONObject(0).put("latitude",17.0).put("longitude",80.0)
        val view=data.projectParent(flags)
        assertEquals(2,view.getChild("a")!!.routeMap.line.size)
        val denied=view.getChild("b")!!
        assertEquals(RouteMapData(),denied.routeMap)
        assertTrue(denied.stops.single().latitude.isNaN())
        assertTrue(denied.stops.single().longitude.isNaN())
    }
    @Test fun scopedChildren(){
        val view=fixture().projectParent(flags)
        assertEquals(2,view.children.size)
        assertNull(view.getChild("x"))
        val a=view.getChild("a")!!
        assertEquals(StudentStatus.PICKED,a.studentStatus)
        assertEquals(17.2,a.latitude!!,0.001)
        assertEquals(2,a.etaMinutes)
        assertEquals("s",a.stops.single().stopId)
        val b=view.getChild("b")!!
        assertNull(b.latitude)
        assertNull(b.etaMinutes)
        assertEquals(StudentStatus.NOT_PICKED_YET,b.studentStatus)
        assertFalse(view.prefsByChild.getValue("b").picked)
        assertEquals("n",view.notifications.single().id)
        assertNull(view.offline().getChild("a")!!.etaMinutes)
        assertNull(view.offline().getChild("a")!!.latitude)
    }
    @Test fun correctionAndStaleness(){
        val data=fixture()
        data.getJSONArray("attendance").getJSONObject(1).put("status","pending")
        data.getJSONArray("bus_live_state").getJSONObject(0).put("location_freshness","stale")
        val child=data.projectParent(flags).getChild("a")!!
        assertNull(child.latitude)
        assertNull(child.etaMinutes)
        assertEquals(StudentStatus.NOT_PICKED_YET,child.studentStatus)
        assertEquals(StudentStatus.DROPPED,statusOf("deboarded"))
        assertEquals(StudentStatus.ABSENT,statusOf("absent"))
        assertEquals(StudentStatus.UNAVAILABLE,statusOf(null))
    }
    @Test fun loginPreservesCredentials(){
        val body=parentLoginBody("SCH-01","00123"," 00Aa!xyz ")
        assertEquals("00123",body.getString("admission_number"))
        assertEquals(" 00Aa!xyz ",body.getString("password"))
    }
    @Test fun localPresentation(){
        val view=fixture().projectParent(flags)
        val item=view.notifications.single()
        val prefs=view.prefsByChild.getValue("a")
        assertTrue(presentable(item,prefs,emptySet()))
        assertFalse(presentable(item.copy(isRead=true),prefs,emptySet()))
        assertFalse(presentable(item,prefs,setOf(item.id)))
        assertFalse(presentable(item,prefs.copy(picked=false),emptySet()))
        assertFalse(presentable(item,null,emptySet()))
    }
    @Test fun reconnect(){
        assertTrue(isUpdate("data: {}"))
        assertFalse(isUpdate(": heartbeat"))
        assertEquals(1000L,retryDelay(0))
        assertEquals(32000L,retryDelay(20))
    }
    @Test fun transport()=runBlocking {
        ServerSocket(0,1,InetAddress.getByName("127.0.0.1")).use { server->
            server.soTimeout=10000
            val api=ParentApi("http://127.0.0.1:"+server.localPort)
            val token=UUID.randomUUID().toString()
            for(status in listOf(200,401,403)){
                val captured=async(Dispatchers.IO){
                    server.accept().use { socket->
                        socket.soTimeout=5000
                        val reader=socket.getInputStream().bufferedReader()
                        val headers=generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                        val n=headers.find { it.startsWith("Content-Length:",true) }?.substringAfter(":")?.trim()?.toInt()?:0
                        val payload=CharArray(n){reader.read().toChar()}.concatToString()
                        socket.getOutputStream().write("HTTP/1.1 $status Test\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}".toByteArray())
                        headers to payload
                    }
                }
                val e=runCatching {
                    if(status==200)api.call("/auth/parent/request",body=JSONObject().put("school_code","S"))
                    else api.call("/me/snapshot",token)
                }.exceptionOrNull()
                val (headers,payload)=captured.await()
                assertFalse(headers.first().contains(token))
                if(status==200){
                    assertNull(e)
                    assertEquals("S",JSONObject(payload).getString("school_code"))
                }else{
                    assertEquals(status,(e as RequestFailure).status)
                    assertTrue(headers.any { it.equals("Authorization: Bearer "+token,true) })
                }
            }
        }
    }
}


