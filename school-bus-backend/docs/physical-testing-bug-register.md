# Physical testing bug register

## FM-001 · Fleet Manager · High · Open

On 14 December 2026, sign in as the fleet manager during an active morning trip and open Map (FLEET-04). Expected a geographic map with the active bus at its reported position. The tester saw only a grid. No screenshot supplied. Geographic display failed. Marker freshness needs a separate check.

GET /api/v1/fleet/live returned 200. PostgreSQL bus_live_state for DEMO-2 showed a heartbeat age of 2.5 seconds and a location age of 263.6 seconds at 10:18:13 IST. Six location records had previously been observed for trip 5bd26d65-e3b7-4201-bd6d-6d2d9982084f. No ETA records were present.

Local Fleet Manager MapScreen.kt lines 376–430 draw a schematic canvas and filter markers by position. This explains the grid. The installed build has not been independently matched. Verify marker behavior with fresh GPS, then evaluate a geographic map layer with location age labels. No fix applied.

## PA-001 · Parent App · Attendance time formatting · Medium · Open

On 14 December 2026 during PARENT-06, select Demo Student 1-6 in Attendance after boarding. Expected a readable local pickup time such as 10:28 AM IST for a phone set to India time. The tester reported a formatting issue. The exact phone text is unconfirmed. No screenshot supplied.

POST /api/v1/sync returned 200 in 23 ms. PostgreSQL attendance for DEMO-006 recorded boarding at 10:28:08.874543 IST, version 1. Check GET /api/v1/me/snapshot. ParentSnapshot.kt:36 passes the timestamp through and AttendanceScreen.kt:338,370 renders the supplied strings. Format pickup and drop times in Asia/Kolkata per business-rules.md lines 40–42, using the requested 12-hour clock with AM/PM. Keep missing times distinct. Verify both fields on device.

### Present and Absent time labels

Under Present and Absent, show only the relevant local time in h:mm AM/PM format, for example 10:46 AM. Exclude the date, seconds and zone suffix. Show the pickup or drop time for present records and absent_time for absences. Leave missing times unset. AttendanceScreen.kt currently renders an absent label without the time. ParentSnapshot.kt should retain absent_time when available. Verify morning and afternoon records separately.

### PARENT-13 · Confirmed UTC display defect

On 14 December 2026, board DEMO-009 offline, reconnect, then view the child's attendance in Parent. The tester saw 05:16:35. PostgreSQL version 3 shows boarded_time and server_received_at at 05:16:35.325134 UTC, which should display as 10:46:35 AM IST. The device recorded 10:44:52.052 IST. The 103-second delay is separate from the display error. The contract specifies server time for boarded_time. Consider separately labeling the device time for offline events. No backend defect established. No fix applied.

## TRIP-001 · Completed trip attendance · Medium, provisional · Open

On 14 December 2026, complete DEMO-2 morning pickup with three boarded and two absent. The tester reports that boarded students disappeared after ending the trip. App and screen pending confirmation. Expect completed attendance to remain available in history. An empty active-trip view alone would be expected after completion.

POST /api/v1/trips/5bd26d65-e3b7-4201-bd6d-6d2d9982084f/end returned 200 in 15 ms at 10:55:06 IST. PostgreSQL retained all five trip_session_students rows and attendance timestamps. DEMO-006, DEMO-009 and DEMO-010 remained boarded. DEMO-007 and DEMO-008 remained absent. No screenshot supplied.

Check whether the affected screen reads only ongoing trips. Compare its history response with the saved roster before recommending a change. If history omits records, load the completed trip by session ID and preserve its attendance. No changes applied.

### Cross-app completion requirement

After completing pickup or drop, retain each student's final status in the relevant student, attendance and trip views of Conductor, Parent, Fleet Manager and School Dashboard, subject to existing permissions. Keep pickup and drop results separate. Pickup shows Boarded or Absent. Drop shows Deboarded or Absent. Preserve Pending if unresolved. Do not infer a drop from pickup completion. Verify after refresh and reopening, including after the next trip starts. Clear live tracking and ETA for completed trips. Pickup visibility was reported missing. Drop completion and the affected screens still need verification.

## PA-003 · Parent App · Attendance child name mismatch · High, provisional · Open

After morning trip completion, select Demo Student 1-9 on Home and open Attendance. Tester reported an incorrect student name. Exact visible text pending. Expected an unambiguous name identifying the child whose history is shown. No evidence yet of data exposure or incorrect storage.

PostgreSQL shows the signed-in parent linked to DEMO-007 through DEMO-010. DEMO-009 is Demo Student 1-9, boarded at 10:46:35 IST. Check GET /api/v1/me/snapshot. ParentSnapshot.kt groups attendance by student ID. SafeRideComponents.kt:279 uses only the first word for selector labels, identical for all four demo children. SafeRideViewModel.kt:165–166 maintains independent Home and Attendance selections.

Verify the label and selected record separately. Recommend distinct full names or admission numbers and a consistent selection across screens. Related to PA-002. No fix applied.

## PA-004 · Parent App · Attendance card date and wrapping · Low · Open

Open Attendance for the completed morning trip on 14 December 2026. Tester requested a compact single-line date. Expected 14/12/2026 in DD/MM/YYYY format without wrapping, clipping or overlap. ParentSnapshot.kt uses the first ten characters of the trip start timestamp, and AttendanceScreen.kt displays record.date directly. Exact device wrapping is unconfirmed. Check GET /api/v1/me/snapshot against trip_sessions.started_at. Convert the instant to Asia/Kolkata before formatting and size the date area for one line. Verify on narrow screens and with larger text.

## CON-001 · Conductor · Pre-start drop roster · Clarified, excluded from defect count

For Demo drop 2, show all assigned students in the attendance panel before departure, including those absent on pickup. The tester confirmed that marking is unavailable until trip start. This is expected behavior. Keep the panel visible and read-only until the selected trip starts. Do not automatically carry morning absence into afternoon attendance.

At initial inspection PostgreSQL showed no drop session or attendance rows. TripDetailsScreen.kt exposes the attendance entry point. Its visibility is intentional. Verify roster completeness on device separately. No fix requested for panel visibility.

## PA-005 · Parent App · Separate pickup and drop cards · Medium · Open

For Student 1-9, open Attendance after afternoon deboarding on 14 December 2026. The tester reports a second card for drop. Expected one daily card per child, with pickup preserved and drop updated under the Home icon. Undo should clear only the affected trip entry.

PostgreSQL confirms separate pickup and drop records. Student 1-9 was boarded then deboarded. Student 1-7 was absent on pickup and pending on drop. Keep the underlying trip histories separate. Check GET /api/v1/me/snapshot. ParentSnapshot.kt maps each trip to a record. AttendanceScreen.kt:291 branches on absence for the entire record and lines 362–370 render the Home icon and time.

Group the display by child and school-local date. Proposed absence behavior is to label each absent leg independently with Absent and its local 12-hour time. Keep the other leg visible, including when pending. If both are absent, retain both times on one card. Verify filters, undo, reopening and date boundaries. No changes applied.

## DASH-001 · School Dashboard · Attendance rows and controls · Medium · Open

On 14 December 2026 open Attendance and filter DEMO-2 after both trips finish. The tester reports a separate card for deboarding. Expected one daily row per child, with compact P (Present / boarded), A (Absent) and D (Deboarded) buttons. Update the same row after drop. Keep completed trips read-only and respect permissions for active trips.

GET /api/v1/me/snapshot supplies separate attendance records per trip. PostgreSQL retained ten records for five children. School Web store/backend.ts:119 maps each attendance entry individually. Group by student ID and school-local date for display while retaining trip IDs, timestamps and undo history. Verify five rows for this test date.

### Cross-app display rule · Updates PA-005 and TRIP-001

When pickup is absent, show Absent and omit the deboarded status, D indicator and drop time across all attendance displays. Verify with DEMO-007 and DEMO-008. Keep these students on the Conductor drop roster per CON-001. This display request does not change stored records or automatically mark the drop trip absent. If a real deboarding event exists after pickup absence, flag the conflict for review and preserve the event in audit history. Current contracts treat trips independently. No behavior changes applied.

## Requested improvements · Separate from defect counts

### PA-002 · Parent App · Child details popup · Open

On Attendance, tap a child. AttendanceScreen.kt:144–148 connects the selector to child selection. Request a popup showing the selected child’s full name. Suggested additional fields are admission number, class, section and assigned bus, when available. Preserve attendance selection on dismissal. Use only that parent’s authorized child details from GET /api/v1/me/snapshot. Check DEMO-006 and switch siblings to verify isolation. Device popup behavior has not been independently confirmed.

### FM-002 · Fleet Manager · Active Buses count · Open

Open the dashboard and inspect Active Buses. DashboardScreen.kt:79,214–215 displays only the number of buses with Online status. Request active/total format, for example 2/10 when two of ten visible buses are online. Preserve the existing Online definition unless trip activity is explicitly chosen. Use the same authorized fleet for both counts. Check GET /api/v1/fleet/live against buses and bus_live_state. The test school has two buses, so one online would display 1/2. Verify updates on status changes and 0/0 for an empty fleet.








### FM-003 · Fleet Manager · Bus Management card ETA and refresh · Open

Show only the local arrival time in the ETA field, for example 5:10 PM, or -- when unavailable. Keep a clearly visible refresh button beside each ETA. Refresh the selected bus without changing cards or leaving the screen. Preserve automatic updates. BusManagementScreen.kt lines 799–811 already reference bus.etaText and onRefreshEta. Verify visibility and behavior on the installed build, including missing and stale ETA, before deciding what needs changing. No implementation changes.



## Implementation follow-up for selected requests

The open entries above describe the original device run. The selected changes now have client implementations. Device acceptance remains pending.

| ID | Implementation | Retest |
|---|---|---|
| DASH-001 | One daily attendance row with permission-aware P, A and D actions. | Edge displayed five locked rows for ten completed records. Check each permitted action on a new active trip. |
| DASH-001 absence rule | The dashboard hides D and drop time after pickup absence. Parent suppresses the matching drop entry, Fleet shows absence and Conductor retains the child without a drop action. | Edge confirmed DEMO-007 and DEMO-008. Recheck the Android screens after updating the builds. |
| TRIP-001 | Conductor retains the latest completed session per template, Fleet the latest roster for each bus, and Parent keeps completed attendance separate from live tracking. | Verify the completed status after closing, reopening and selecting another trip. |
| PA-002 | Tapping the attendance selector opens a dialog with linked child details. | Check sibling switching and dismissal. |
| FM-002 | Dashboard uses the online count and total visible fleet. | Check 0/2 and 1/2 with both buses visible. |

FM-003 remains deferred. Attendance events and completed trip records were not rewritten.
