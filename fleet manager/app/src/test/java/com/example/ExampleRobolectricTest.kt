package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import com.example.ui.viewmodel.FleetLoginState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FleetDatabase
import com.example.data.local.FleetPreferences
import com.example.data.local.NotificationSettings
import com.example.data.local.SessionState
import com.example.data.local.ThemeMode
import com.example.data.repository.LegacyRoomRepository
import com.example.data.seed.LegacyFleetFixture
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.BusDetailScreen
import com.example.ui.screens.BusManagementScreen
import com.example.ui.screens.ConductorManagementScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.screens.RoutesDirectoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TripManagementScreen
import com.example.ui.screens.ViewConductorScreen
import com.example.ui.screens.ViewTripScreen
import com.example.ui.theme.FleetManagerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FleetDatabase
    private lateinit var repository: LegacyRoomRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FleetDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LegacyRoomRepository(db, FleetPreferences(context))
    }

    @After
    fun teardown() {
        com.example.data.seed.FleetSeedData.routesDirectory = emptyList()
        db.close()
    }

    @Test
    fun `app name matches Fleet Manager`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Fleet Manager", appName)
    }

    @Test
    fun `seed data populates school scoped buses conductors trips records and alerts`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        assertEquals(5, repository.observeBuses("SCH-204").first().size)
        assertEquals(3, repository.observeConductors("SCH-204").first().size)
        assertEquals(5, repository.observeTrips("SCH-204").first().size)
        assertEquals(5, repository.observeRecords("SCH-204").first().size)
        assertEquals(6, repository.observeAlerts("SCH-204").first().size)
    }

    @Test
    fun `disabling conductor preserves trip assignment history`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        val initial = repository.observeConductors("SCH-204").first().first()
        val nextStatus = repository.toggleConductorStatus(initial)
        assertEquals("Disabled", nextStatus)

        val updated = repository.observeConductorById(initial.id, "SCH-204").first()!!
        assertEquals("Disabled", updated.status)
        assertEquals(initial.previousTripsSerialized, updated.previousTripsSerialized)
        assertEquals(initial.currentTrip, updated.currentTrip)
    }

    @Test
    fun `trip creation allows overlapping active bus assignment without availability check`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        val trips = repository.observeTrips("SCH-204").first()
        val result = repository.addTrip(
            schoolId = "SCH-204",
            name = "Extra Trip",
            tripType = "Pickup",
            busNumber = "Bus 04",
            conductorName = "Suresh Nair",
            existingTrips = trips
        )
        assertTrue(result.isSuccess)
    }

    @Test
    fun `login requires and preserves password`() {
        var submitted = ""
        composeTestRule.setContent {
            FleetManagerTheme {
                LoginScreen(false, FleetLoginState(), { school, manager, password ->
                    submitted = "$school/$manager/$password"
                })
            }
        }
        for (label in listOf("School Code", "Username", "Password")) {
            composeTestRule.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("school_code_input").performScrollTo().performTextReplacement("SCH-204")
        composeTestRule.onNodeWithTag("login_submit_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("manager_code_input").performScrollTo().performTextReplacement("fm-01")
        composeTestRule.onNodeWithTag("login_submit_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("password_input").performScrollTo().performTextReplacement("00Ab!5678 ")
        composeTestRule.onNodeWithText("Show").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Hide").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Show").assertExists()
        composeTestRule.onNodeWithTag("login_submit_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("SCH-204/fm-01/00Ab!5678 ", submitted)
    }

    @Test
    fun `view conductor opens edit reset password and delete confirmation dialogs`() {
        val sampleConductor = LegacyFleetFixture.conductors.first().copy(id = 1L)
        var deletedId: Long? = null
        composeTestRule.setContent {
            FleetManagerTheme {
                ViewConductorScreen(
                    conductor = sampleConductor,
                    isProcessing = false,
                    onBackClick = {},
                    onUpdateConductor = { _, _, _, onResult -> onResult(Result.success(Unit)) },
                    onGenerateTempPassword = { "Tmp#1234" },
                    onToggleConductorStatus = { _, onComplete -> onComplete("Disabled") },
                    onDeleteConductor = { deletedId = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("edit_conductor_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Edit Conductor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dialog_close_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reset_password_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("School administrator access required").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tmp#1234").assertDoesNotExist()
        composeTestRule.onNodeWithTag("temp_password_done_button").assertDoesNotExist()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("toggle_conductor_status_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Disable Conductor Account").assertIsDisplayed()
        composeTestRule.onNodeWithTag("confirm_dialog_cancel").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("delete_conductor_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_dialog_confirm").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1L, deletedId)
    }

    @Test
    fun `dashboard screen displays header alerts icon and triggers navigation actions`() {
        var openedBuses = false
        var headerAlertsClicked = false
        var toggledOffline = false
        composeTestRule.setContent {
            FleetManagerTheme {
                DashboardScreen(
                    session = SessionState(isLoggedIn = true, isOfflineMode = true),
                    buses = LegacyFleetFixture.buses,
                    trips = LegacyFleetFixture.trips,
                    alerts = LegacyFleetFixture.alerts,
                    onToggleOffline = { toggledOffline = true },
                    onRetrySync = {},
                    onViewAllAlerts = { headerAlertsClicked = true },
                    onAlertClick = {},
                    onOpenBusManagement = { openedBuses = true },
                    onOpenTripManagement = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("dashboard_offline_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_header_alerts_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText("Active Buses").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_bus_management").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("dashboard_sync_toggle").performClick()
        assertTrue(openedBuses)
        assertTrue(headerAlertsClicked)
        assertTrue(toggledOffline)
    }

    @Test
    fun `records screen shows pickup drop badge and filters by search query`() {
        composeTestRule.setContent {
            FleetManagerTheme {
                RecordsScreen(
                    records = LegacyFleetFixture.records.mapIndexed { idx, r -> r.copy(id = idx + 1L) }
                )
            }
        }

        composeTestRule.onNodeWithTag("records_table_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Start").assertIsDisplayed()
        composeTestRule.onNodeWithText("End").assertIsDisplayed()

        composeTestRule.onNodeWithTag("records_search_input").performTextReplacement("Eastgate Route")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Eastgate Route A").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pickup").assertIsDisplayed()
        composeTestRule.onNodeWithText("07:05 AM").assertIsDisplayed()
        composeTestRule.onNodeWithText("07:52 AM").assertIsDisplayed()
        composeTestRule.onNodeWithText("Morning Pickup West").assertDoesNotExist()
    }

    @Test
    fun `alerts screen filters by priority and allows tap to read but refuses swipe deletion`() {
        var acknowledged: Long? = null
        val sampleAlerts = LegacyFleetFixture.alerts.mapIndexed { idx, a -> a.copy(id = idx + 1L) }
        composeTestRule.setContent {
            FleetManagerTheme {
                AlertsScreen(
                    alerts = sampleAlerts,
                    onBackClick = {},
                    onDeleteAlert = { error("Deletion must be unavailable") },
                    onRead = { acknowledged = it.id }
                )
            }
        }

        composeTestRule.onNodeWithTag("alerts_filter_High").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bus Inactive").assertIsDisplayed()

        composeTestRule.onNodeWithTag("alert_swipe_1").performTouchInput { swipeRight() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alert_swipe_1").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1L, acknowledged)
        composeTestRule.onNodeWithTag("alerts_undo_popup").assertDoesNotExist()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("alerts_filter_High").assertIsDisplayed()
    }

    @Test
    fun `bus detail hides maintenance status and edit button`() {
        val sampleBus = LegacyFleetFixture.buses.first().copy(id = 1L)
        composeTestRule.setContent {
            FleetManagerTheme {
                BusDetailScreen(
                    bus = sampleBus,
                    assignedTrips = emptyList(),
                    onBackClick = {},
                    onAddTripClick = {},
                    onTripClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Bus 04").assertIsDisplayed()
        composeTestRule.onNodeWithText("Maintenance status").assertDoesNotExist()
        composeTestRule.onNodeWithTag("edit_bus_button").assertDoesNotExist()
    }

    @Test
    fun `view trip shows disable trip confirmation dialog`() {
        val sampleTrip = LegacyFleetFixture.trips.first().copy(id = 1L)
        var toggledTo: String? = null
        composeTestRule.setContent {
            FleetManagerTheme {
                ViewTripScreen(
                    trip = sampleTrip,
                    isProcessing = false,
                    onBackClick = {},
                    onEditClick = {},
                    onViewOnMapClick = {},
                    onViewRecordsClick = { _, _ -> },
                    onToggleTripStatus = { _, onComplete ->
                        toggledTo = "Disabled"
                        onComplete("Disabled")
                    },
                    onDeleteTrip = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Route not recorded").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("view_trip_route_dropdown").assertDoesNotExist()
        composeTestRule.onNodeWithTag("view_trip_toggle_status_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_dialog_confirm").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Disabled", toggledTo)
        composeTestRule.onNodeWithText(sampleTrip.scheduledTime).assertIsDisplayed()
    }


    @Test
    fun `map screen recovers from empty filter without inventing school or bus positions`() {
        val sampleBuses = LegacyFleetFixture.buses.mapIndexed { idx, b -> b.copy(id = idx + 1L) }
        composeTestRule.setContent {
            FleetManagerTheme {
                MapScreen(buses = sampleBuses)
            }
        }

        composeTestRule.onNodeWithText("Location unavailable").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("School").assertDoesNotExist()

        composeTestRule.onNodeWithTag("map_search_input").performTextReplacement("999")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("map_empty_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_clear_filters_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("map_fleet_row_04").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `records clear filters restores table after empty search`() {
        composeTestRule.setContent {
            FleetManagerTheme {
                RecordsScreen(
                    records = LegacyFleetFixture.records.mapIndexed { idx, r -> r.copy(id = idx + 1L) }
                )
            }
        }

        composeTestRule.onNodeWithTag("records_search_input").performTextReplacement("NoMatchingTrip")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("records_empty_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("records_clear_filters_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("records_table_card").assertIsDisplayed()
    }

    @Test
    fun `trip creation and disable sync bus and conductor assignments`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        val buses = repository.observeBuses("SCH-204").first()
        val trips = repository.observeTrips("SCH-204").first()

        // Bus 11 initially has no trips; create a Scheduled trip for Bus 11 & Ramesh Kumar
        val addedId = repository.addTrip(
            schoolId = "SCH-204",
            name = "North Shuttle Sync",
            tripType = "Pickup",
            busNumber = "Bus 11",
            conductorName = "Ramesh Kumar",
            existingTrips = trips
        ).getOrThrow()

        val bus11AfterAdd = repository.observeBuses("SCH-204").first().first { it.busNumber == "Bus 11" }
        val rameshAfterAdd = repository.observeConductors("SCH-204").first().first { it.fullName == "Ramesh Kumar" }
        assertEquals("North Shuttle Sync", bus11AfterAdd.currentTripName)
        assertEquals("Ramesh Kumar", bus11AfterAdd.conductorName)
        assertEquals("North Shuttle Sync", rameshAfterAdd.currentTrip)

        val addedTrip = repository.observeTripById(addedId, "SCH-204").first()!!
        repository.toggleTripStatus(addedTrip)
        val bus11AfterDisable = repository.observeBuses("SCH-204").first().first { it.busNumber == "Bus 11" }
        assertEquals("Unassigned", bus11AfterDisable.currentTripName)
    }

    @Test
    fun `theme mode defaults to dark and persists changes`() = runTest {
        assertEquals(ThemeMode.DARK, repository.themeModeFlow.first())
        repository.setThemeMode(ThemeMode.LIGHT)
        assertEquals(ThemeMode.LIGHT, repository.themeModeFlow.first())
        repository.setThemeMode(ThemeMode.SYSTEM)
        assertEquals(ThemeMode.SYSTEM, repository.themeModeFlow.first())
    }

    @Test
    fun `settings screen displays appearance options and switches theme mode in dark mode`() {
        var selectedMode: ThemeMode = ThemeMode.DARK
        composeTestRule.setContent {
            FleetManagerTheme(darkTheme = true) {
                SettingsScreen(
                    settings = NotificationSettings(),
                    onBackClick = {},
                    onToggleSetting = { _, _ -> },
                    themeMode = selectedMode,
                    onThemeModeChange = { selectedMode = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("theme_option_dark").assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_option_light").assertIsDisplayed().performClick()
        assertEquals(ThemeMode.LIGHT, selectedMode)
        composeTestRule.onNodeWithTag("theme_option_system").assertIsDisplayed().performClick()
        assertEquals(ThemeMode.SYSTEM, selectedMode)
    }

    @Test
    fun `dark live tracking screen keeps fleet list available without simulated telemetry`() {
        val sampleBuses = LegacyFleetFixture.buses.mapIndexed { idx, b -> b.copy(id = idx + 1L) }
        composeTestRule.setContent {
            FleetManagerTheme(darkTheme = true) {
                MapScreen(buses = sampleBuses)
            }
        }

        composeTestRule.onNodeWithText("Live Fleet Tracking").assertIsDisplayed()
        composeTestRule.onNodeWithText("Location unavailable").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("map_telemetry_switch").assertDoesNotExist()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("map_fleet_list_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `bus management prevents deleting bus with active trip and opens students modal`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        val buses = repository.observeBuses("SCH-204").first()
        val bus04 = buses.first { it.busNumber == "Bus 04" }
        val bus11 = buses.first { it.busNumber == "Bus 11" }

        // Bus 04 has Ongoing trip Oakridge Express -> deletion must fail
        val deleteActiveResult = repository.deleteBus(bus04.id, "SCH-204")
        assertTrue(deleteActiveResult.isFailure)

        // Bus 11 has no active trip -> deletion succeeds
        val deleteIdleResult = repository.deleteBus(bus11.id, "SCH-204")
        assertTrue(deleteIdleResult.isSuccess)
    }

    @Test
    fun `bus management horizontal cards filter and show active trip delete block modal`() {
        val sampleBuses = LegacyFleetFixture.buses.mapIndexed { idx, b -> b.copy(id = idx + 1L) }
        val sampleTrips = LegacyFleetFixture.trips.mapIndexed { idx, t -> t.copy(id = idx + 1L) }
        composeTestRule.setContent {
            FleetManagerTheme {
                BusManagementScreen(
                    schoolId = "SCH-204",
                    buses = sampleBuses,
                    trips = sampleTrips,
                    isProcessing = false,
                    onBackClick = {},
                    onBusClick = {},
                    onAddBus = { _, _, _, _, _, onRes -> onRes(Result.success(99L)) }
                )
            }
        }

        composeTestRule.onNodeWithTag("bus_filter_Online").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bus_delete_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bus_delete_blocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bus_delete_blocked_ok").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bus_action_students_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bus_students_close_button").performClick()
    }

    @Test
    fun `trips enforce only one active ongoing trip per bus`() = runTest {
        repository.ensureSeeded(LegacyFleetFixture.DEFAULT_SCHOOL_ID)
        val trips = repository.observeTrips("SCH-204").first()

        // Bus 04 already has Ongoing trip "Oakridge Express"; adding another Ongoing on Bus 04 must fail
        val conflictResult = repository.addTrip(
            schoolId = "SCH-204",
            name = "Conflicting Active Trip",
            tripType = "Drop",
            busNumber = "Bus 04",
            conductorName = "Suresh Nair",
            existingTrips = trips,
            status = "Ongoing"
        )
        assertTrue(conflictResult.isFailure)

        // TripManagementScreen displays rule banner and Active filter
        composeTestRule.setContent {
            FleetManagerTheme(darkTheme = true) {
                TripManagementScreen(
                    trips = trips,
                    buses = LegacyFleetFixture.buses,
                    conductors = LegacyFleetFixture.conductors,
                    onBackClick = {},
                    onTripClick = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("trips_rule_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("trip_tab_Active").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Oakridge Express").assertIsDisplayed()
    }

    @Test
    fun `routes directory is read only and opens stop sequence modal and live tracking`() {
        com.example.data.seed.FleetSeedData.routesDirectory = LegacyFleetFixture.routesDirectory
        var trackedBus: String? = null
        composeTestRule.setContent {
            FleetManagerTheme {
                RoutesDirectoryScreen(
                    trips = LegacyFleetFixture.trips,
                    onBackClick = {},
                    onOpenLiveTracking = { trackedBus = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("routes_readonly_indicator").assertIsDisplayed()
        composeTestRule.onNodeWithTag("route_view_stops_RT-101").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("route_modal_map_preview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("route_modal_live_tracking_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals("Bus 04", trackedBus)
    }

    @Test
    fun `conductors screen searches by id and requires administration for password reset`() {
        val sampleConductors = LegacyFleetFixture.conductors.mapIndexed { idx, c -> c.copy(id = idx + 1L) }
        composeTestRule.setContent {
            FleetManagerTheme(darkTheme = true) {
                ConductorManagementScreen(
                    conductors = sampleConductors,
                    buses = LegacyFleetFixture.buses,
                    trips = LegacyFleetFixture.trips,
                    isProcessing = false,
                    onBackClick = {},
                    onConductorClick = {},
                    onGenerateTempPassword = { "Tmp#9876" },
                    onAddConductor = { _, _, _, onRes -> onRes(Result.success(99L)) }
                )
            }
        }

        composeTestRule.onNodeWithTag("conductor_search_input").performTextReplacement("con-01")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Suresh Nair").assertIsDisplayed()

        composeTestRule.onNodeWithTag("conductor_hold_reset_1")
            .performSemanticsAction(SemanticsActions.OnLongClick)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("School administrator access required").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tmp#9876").assertDoesNotExist()
    }
}


