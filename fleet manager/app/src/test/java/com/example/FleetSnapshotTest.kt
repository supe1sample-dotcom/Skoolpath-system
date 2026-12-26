package com.example

import com.example.data.repository.FleetSnapshot
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],manifest=Config.NONE)
class FleetSnapshotTest {
    private val id="00000000-0012-4010-9900-000000000001"
    private fun data()=JSONObject("""{"actor":{"userId":"a"},"school":{"id":"s","school_name":"School","timezone":"Asia/Kolkata"},
        "buses":[{"id":"$id","school_bus_number":"New","is_active":true}]}""")

    @Test fun recordedStopsFollowTripIdentityAndSequence() {
        val input=data().put("trip_templates",JSONArray("""[{"id":"$id","route_id":"r","route_recorded":true}]"""))
            .put("routes",JSONArray("""[{"id":"other","route_name":"Same"},{"id":"r","route_name":"Same"}]"""))
            .put("route_stops",JSONArray("""[{"route_id":"r","stop_id":"b","stop_sequence":2},{"route_id":"r","stop_id":"a","stop_sequence":1}]"""))
            .put("stops",JSONArray("""[{"id":"b","stop_name":"East"},{"id":"a","stop_name":"West"}]"""))
        val snapshot=FleetSnapshot(input,emptyList(),emptyList())
        assertEquals("r",snapshot.trips.single().activeRoute)
        assertEquals(listOf("West","East"),snapshot.routes.single { it.id=="r" }.stops.map { it.stopName })
        input.getJSONArray("trip_templates").getJSONObject(0).put("route_recorded",false)
        assertEquals("",FleetSnapshot(input,emptyList(),emptyList()).trips.single().activeRoute)
    }
    @Test fun completedRosterKeepsStatusesAndRespectsPickupAbsence() {
        val snapshot = data()
            .put("students", JSONArray("""[{"id":"a"},{"id":"b"}]"""))
            .put("trip_sessions", JSONArray("""[
                {"id":"p","bus_id":"$id","trip_type_snapshot":"pickup","status":"completed","started_at":"2026-12-14T04:42:00Z"},
                {"id":"d","bus_id":"$id","trip_type_snapshot":"drop","status":"completed","started_at":"2026-12-14T09:40:00Z"}]"""))
            .put("attendance", JSONArray("""[
                {"trip_session_id":"p","student_id":"a","status":"absent"},
                {"trip_session_id":"d","student_id":"a","status":"pending"},
                {"trip_session_id":"d","student_id":"b","status":"deboarded"}]"""))
        val roster = FleetSnapshot(snapshot, emptyList(), emptyList()).roster.values.single()
        assertEquals(listOf("Absent","Deboarded"), roster.map { it.stopName })
    }

    @Test fun missingFixDoesNotPlaceMarkerOrInventEta(){
        val bus=FleetSnapshot(data(),emptyList(),emptyList()).buses.single()
        assertTrue(bus.isStaleGps)
        assertTrue(bus.mapXFraction<0)
        assertEquals("--",bus.etaText)
        assertEquals("--",bus.lastGpsTime)
    }
    @Test fun staleFixIsSeparateFromHeartbeat(){
        val row=JSONObject("""{"id":"$id","connection_status":"online","tracking_available":false,
            "latitude":11,"longitude":10,"location_freshness":"stale","school_eta":{"eta_availability":"stale","remaining_seconds":140}}""")
        val stale=FleetSnapshot(data(),listOf(row),emptyList()).buses.single()
        assertEquals("Online",stale.status)
        assertTrue(stale.isStaleGps)
        assertFalse(stale.etaText.contains("140"))
        row.put("last_location_at","2026-01-01T03:15:00.000Z")
        row.put("tracking_available",true).put("location_freshness","fresh")
        row.getJSONObject("school_eta").put("eta_availability","fresh")
        val fresh=FleetSnapshot(data(),listOf(row),emptyList()).buses.single()
        assertEquals("08:45 AM",fresh.lastGpsTime)
        assertFalse(fresh.isStaleGps)
        assertEquals("3 mins",fresh.etaText)
    }
    @Test fun compactLabelsKeepOriginalKeys() {
        val input = data()
        input.getJSONArray("buses").getJSONObject(0).put("school_bus_number", "4")
        input.put("users", JSONArray().put(JSONObject().put("id", id).put("role", "conductor")))
        input.put("routes", JSONArray().put(JSONObject().put("id", id)))
        input.put("trip_templates", JSONArray().put(JSONObject().put("id", id)
            .put("scheduled_departure_time", "13:05:00")))
        val snapshot = FleetSnapshot(input, emptyList(), emptyList()) { school, kind, key ->
            assertEquals("s", school)
            assertEquals(id, key)
            if (kind == "route") 101L else 5L
        }
        assertEquals("Bus 04", snapshot.buses.single().busNumber)
        assertEquals("con-05", snapshot.conductors.single().conductorCode)
        assertEquals("RT-101", snapshot.routes.single().displayCode)
        assertEquals(id, snapshot.routes.single().id)
        assertEquals(5L, snapshot.trips.single().displayNumber)
        input.getJSONObject("school").put("display_code", "sch-0007")
        input.getJSONArray("users").getJSONObject(0).put("display_code", "con-12")
        input.getJSONArray("trip_templates").getJSONObject(0).put("display_code", "trp-032")
        val remote = FleetSnapshot(input, emptyList(), emptyList())
        assertEquals("00007", remote.profile.schoolDisplayCode)
        assertEquals("con-12", remote.conductors.single().username)
        assertEquals("con-12", remote.conductors.single().conductorCode)
        assertEquals(32L, remote.trips.single().displayNumber)
        assertEquals("01:05 PM", snapshot.trips.single().scheduledTime)
    }

    @Test fun managerAndSchoolCodesRemainSeparateFromLoginAndDatabaseKeys() {
        val input = data().put("users", JSONArray("""[{"id":"a","role":"fleet_manager","display_code":"fm-03","full_name":"Manager"}]"""))
        input.getJSONObject("school").put("school_code","SCHOOL").put("display_code","00012")
        val profile = FleetSnapshot(input,emptyList(),emptyList()).profile
        assertEquals("s", profile.schoolId)
        assertEquals("SCHOOL", profile.schoolCode)
        assertEquals("00012", profile.schoolDisplayCode)
        assertEquals("fm-03", profile.managerCode)
    }

    @Test fun historyUsesFrozenResourcesAndSchoolTime(){
        val trip=JSONObject("""{"id":"$id","started_at":"2026-01-01T20:00:00.000Z",
            "resource_snapshot":{"school_bus_number":"Old","conductor_name":"Original"}}""")
        val record=FleetSnapshot(data(),emptyList(),listOf(trip,trip)).records.single()
        assertEquals("01:30 AM",record.startTime)
        assertEquals("--",record.endTime)
        assertEquals("Old",record.busShortNum)
        assertEquals("Original",record.conductorName)
        assertEquals("02 Jan 2026",record.date)
        assertEquals("Attendance unavailable",record.status)
    }
}
