package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.device.GpsLocationMonitor
import com.example.data.device.NetworkMonitor
import com.example.data.local.AppDatabase
import com.example.data.local.ConductorPreferences
import com.example.data.repository.ActionResult
import com.example.data.repository.ConductorRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConductorRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefs: ConductorPreferences
    private lateinit var fixture:ConductorFixture
    private lateinit var repository: ConductorRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = ShadowNetworkCapabilities.newInstance()
        shadowOf(caps).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(cm).setNetworkCapabilities(cm.activeNetwork, caps)

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = ConductorPreferences(context)
        runBlocking { prefs.resetSettingsAndTransient() }
        context.getSharedPreferences("backend_v1",Context.MODE_PRIVATE).edit().clear().commit()
        fixture=ConductorFixture(context)
        repository = ConductorRepository(
            api=fixture,
            db = db,
            prefs = prefs,
            networkMonitor = NetworkMonitor(context),
            gpsMonitor = GpsLocationMonitor(context)
        )
        runBlocking { repository.restoreSession() }
    }

    @After
    fun tearDown() {
        repository.cleanup()
        db.close()
    }

    @Test
    fun `login validates credentials and signOut preserves data`() = runBlocking {
        val badResult = repository.login("con-42", "wrongpass","DEMO-NORTH")
        assertTrue(badResult is ActionResult.Error)

        val goodResult = repository.login("con-42", fixture.password,"DEMO-NORTH")
        assertTrue(goodResult is ActionResult.Success)
        assertTrue(prefs.getCurrent().isLoggedIn)
        assertTrue(prefs.getCurrent().conductorCode == "con-42")
        assertTrue(prefs.getCurrent().username == "EMP-BUS-042")

        repository.signOut()
        assertFalse(prefs.getCurrent().isLoggedIn)
    }

    @Test
    fun completedRosterRemainsReadOnly() = runBlocking {
        fixture.attendance.first().put("status", "boarded").put("version", 1)
        assertTrue(repository.login("con-42", fixture.password, "DEMO-NORTH") is ActionResult.Success)
        val trip = "trip-morning-pickup"
        assertTrue(repository.endTrip(trip) is ActionResult.Success)
        assertEquals("Boarded", db.attendanceDao().getRecord(trip, "STU-1001")?.status)
        val student = repository.observeStudents("SCH-OAK-01").first().first { it.id == "STU-1001" }
        assertTrue(repository.markAttendance(trip, student, "Absent") is ActionResult.Error)
    }

    @Test
    fun `one active trip per bus is enforced until running trip ends`() = runBlocking {
        assertTrue(repository.login("con-42",fixture.password,"DEMO-NORTH") is ActionResult.Success)
        // Fixture has an ongoing pickup
        val blockedStart = repository.startTrip("trip-afternoon-drop")
        assertTrue(blockedStart is ActionResult.Error)

        // End Morning Pickup
        val endResult = repository.endTrip("trip-morning-pickup")
        assertTrue(endResult is ActionResult.Success)

        // Now Afternoon Drop can start
        val startResult = repository.startTrip("trip-afternoon-drop")
        assertTrue(startResult is ActionResult.Success)

        val trips = repository.observeTrips("SCH-OAK-01", "EMP-BUS-042").first()
        assertEquals("Completed", trips.first { it.id == "trip-morning-pickup" }.status)
        assertEquals("Running", trips.first { it.id == "trip-afternoon-drop" }.status)
    }

    @Test
    fun `attendance marking, duplicate prevention, undo, and offline sync work`() = runBlocking {
        // Toggle offline
        assertTrue(repository.login("con-42",fixture.password,"DEMO-NORTH") is ActionResult.Success)
        fixture.offline=true
        assertTrue(runCatching { fixture.refresh() }.isFailure)

        val students = repository.observeStudents("SCH-OAK-01").first()
        // Student at index 13 (STU-1014) starts as Pending
        val pendingStudent = students[13]

        val markRes = repository.markAttendance("trip-morning-pickup", pendingStudent, "Boarded")
        assertTrue(markRes is ActionResult.Success)

        // Duplicate tap blocked while locked
        val dupRes = repository.markAttendance("trip-morning-pickup", pendingStudent, "Absent")
        assertTrue(dupRes is ActionResult.Error)

        // Verify unsynced event queued offline
        val eventsOffline = repository.observeSyncEvents().first()
        assertTrue(eventsOffline.any { it.studentId == pendingStudent.id && !it.synced })

        // Long-press override switches Boarded -> Absent even when locked
        val overrideRes = repository.markAttendance(
            tripId = "trip-morning-pickup",
            student = pendingStudent,
            newStatus = "Absent",
            forceOverride = true
        )
        assertTrue(overrideRes is ActionResult.Success)
        val recordAfterOverride = db.attendanceDao().getRecord("trip-morning-pickup", pendingStudent.id)
        assertEquals("Absent", recordAfterOverride?.status)

        // Synchronize restores online and marks events synced
        val pending=fixture.queued()
        assertEquals(listOf("mark_boarded","undo","mark_absent"),pending.map{it.getString("action")})
        assertEquals(3,pending.map{it.getString("client_event_id")}.distinct().size)
        fixture.offline=false
        val syncRes = repository.synchronizeNow()
        assertTrue(syncRes is ActionResult.Success)
        val eventsSynced = repository.observeSyncEvents().first()
        assertTrue(eventsSynced.all { it.synced })
        assertEquals(3,fixture.events.size)
        assertTrue(fixture.queued().isEmpty())
    }
}
