package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import org.junit.Rule
import androidx.compose.ui.test.performTextReplacement
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ConductorUiTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()
    private lateinit var fixture: ConductorFixture
    private val transport = object : org.junit.rules.ExternalResource() {
        private val singleton = com.example.data.BackendApi::class.java.getDeclaredField("instance").apply { isAccessible = true }
        private var previous: Any? = null
        override fun before() {
            previous = singleton.get(null)
            fixture = ConductorFixture(androidx.test.core.app.ApplicationProvider.getApplicationContext())
            fixture.reachable.value = true
            fixture.runs.first().put("trip_name_snapshot","Morning Pickup").put("trip_type_snapshot","pickup")
            singleton.set(null, fixture)
        }
        override fun after() { singleton.set(null, previous) }
    }
    @get:Rule
    val rules: org.junit.rules.RuleChain = org.junit.rules.RuleChain.outerRule(transport).around(composeRule)

    @Test
    fun `login and navigate through dashboard, trip details, attendance, logs, sync, and settings`() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("login_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("login_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("login_error_banner").assertExists()
        composeRule.onNodeWithTag("login_school_input").performScrollTo().performTextReplacement("SCH-OAK-01")
        composeRule.onNodeWithText("Username").assertExists()
        composeRule.onNodeWithTag("login_username_input").performScrollTo().performTextReplacement("CON-42")
        composeRule.onNodeWithTag("login_password_input").performScrollTo().performTextReplacement(fixture.password)
        composeRule.onNodeWithTag("login_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("bus_hero_card").fetchSemanticsNodes().isNotEmpty()
        }

        // Dashboard shows BUS-14 and Morning Pickup
        composeRule.onNodeWithText("BUS-14").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_mark_attendance_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Attendance screen shows Morning Pickup and search bar
        composeRule.onNodeWithTag("student_search_input").assertIsDisplayed()

        // Filter to Pending so first item (STU-1001) is visible, mark Boarded, and verify the undo action appears
        composeRule.onNodeWithTag("filter_pill_Pending").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_boarded_STU-1001").performClick()
        composeRule.waitForIdle()
        composeRule.waitUntil(10000) {
            composeRule.onAllNodesWithTag("undo_attendance").fetchSemanticsNodes().isNotEmpty()
        }

        // Switch to Boarded filter; holding Absent briefly (< 2.5s) does NOT change Boarded -> Absent,
        // while holding Absent for 2.5s changes STU-1001 from Boarded to Absent
        composeRule.onNodeWithTag("filter_pill_Boarded").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("btn_absent_STU-1001").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_absent_STU-1001").performScrollTo().assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("btn_absent_STU-1001").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(1_000L)
        composeRule.onNodeWithTag("btn_absent_STU-1001").performTouchInput {
            up()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        // Still Boarded
        composeRule.onNodeWithTag("student_row_STU-1001").assertIsDisplayed()

        // Now long press Absent for 2.5s+
        composeRule.onNodeWithTag("btn_absent_STU-1001").performScrollTo().assertIsDisplayed()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("btn_absent_STU-1001").performTouchInput {
            down(center)
        }
        composeRule.mainClock.advanceTimeBy(2_700L)
        composeRule.onNodeWithTag("btn_absent_STU-1001").performTouchInput {
            up()
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("student_row_STU-1001").fetchSemanticsNodes().isEmpty()
        }

        // Verify STU-1001 now appears under Absent filter
        composeRule.onNodeWithTag("filter_pill_Absent").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("student_row_STU-1001").assertIsDisplayed()

        // Navigate back from Attendance
        composeRule.onNodeWithTag("back_button").performClick()
        composeRule.waitForIdle()

        // Navigate to Logs via bottom bar
        composeRule.onNodeWithTag("nav_logs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Trip logs").assertIsDisplayed()
        composeRule.onNodeWithText("Morning Pickup", substring = true).assertExists()

        // Navigate to Sync via bottom bar
        composeRule.onNodeWithTag("nav_sync").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Connectivity & Sync").assertIsDisplayed()

        // Navigate back to Home and open Settings
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Conductor profile").assertIsDisplayed()
        composeRule.onNodeWithText("BUS-14").assertDoesNotExist()
        composeRule.onNodeWithText("KA-01-AB-4829").assertDoesNotExist()

        // Toggle dark mode setting
        composeRule.onNodeWithTag("setting_dark_mode").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Sign out returns to Login screen
        composeRule.onNodeWithTag("sign_out_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("login_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("login_button").performScrollTo().assertIsDisplayed()
    }
}



