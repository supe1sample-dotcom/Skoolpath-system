# Parent mapping

## Step 16

The current application uses com/example/data/ParentApi.kt, ParentSnapshot.kt and SessionStore.kt with ui/viewmodel/SafeRideViewModel.kt. LoginScreen requests a school and admission challenge and submits a six-digit OTP to /auth/parent/request and /auth/parent/verify. Server implementation depends on Step 17. The later [debug demo exception](../parent-authentication-contract.md) applies only to Oakridge. The other OTP endpoints remain proposed.

ParentSnapshot.projectParent is a Kotlin extension on JSONObject. It joins verified active children from GET /me/snapshot, GET /me/features?student_id per child, active attendance, trip template, GPS and fresh trip_stop_eta for the selected or assigned route stop. Pending, boarded, deboarded and absent map to Pending, Picked, Dropped and Absent. A missing current record displays Unavailable. The schematic uses latitude and longitude. SSE data triggers a new projection with a polling fallback. Elapsed seconds are rounded up only for display. PUT /me/children/{id}/stop and PATCH /me/children/{id}/notification-preferences and /notifications/{id}/read return control to a new snapshot. The default interval is five minutes. Local hiding is reversible.

Everything below records older behavior and is superseded for the current client.


## Historical Step 7.1 source finding

The checked Parent App uses SafeRideSampleData and local preferences. BackendApi.kt and ParentSnapshot.kt are absent. The earlier integration descriptions below describe the historical adapter and intended mapping. Current code cannot hydrate the documented authenticated backend snapshot or persist changes through those adapters. No incompatible replacement HTTP payload was found. Future integration must obtain /me/features?student_id={uuid} per verified child and handle restricted or empty projections.

## Historical mapping

Sources: `parent app/.../data/model/SafeRideModels.kt`, `data/repository/SafeRideRepository.kt`, `ui/viewmodel/SafeRideViewModel.kt`, Login/AddStudent/StopSelection/NotificationSettings screens. Local preferences coexist with the backend projections. Endpoints relative to /api/v1.

LoginScreen calls demo challenge/verify; BackendApi caches the actor snapshot. ParentSnapshot joins child, template, session, attendance, assigned conductor and live state by backend IDs. A selected stop is persisted with PUT; preferences use PATCH. The UI derives ETA from eligible snapshot rows and suppresses it when the bus is offline. Production verification and push remain open.

| Local model/field → | Canonical backend → | Conversion / authority | Source endpoint | Unresolved gap |
|---|---|---|---|---|
| schoolCode/admissionNumber login; saveLoginSession | demo challenge/verify; verified ParentStudentLink | Demo bearer from a consumed challenge | POST auth/demo-parent/request; POST auth/demo-parent/verify | Production OTP and self-service child linking P01 |
| ChildBusInfo.id/name/admissionNumber/initials | Student.id/full_name/admission_number | Match returned student UUID; initials derived from name; selected child keyed by UUID | GET me/children | Demo generated student_* IDs and createStudentFromAdmission do not prove identity |
| Added students/selectedChild/attendanceChild | Array of verified linked students; user + school + child cache key | Multi-child server list is supported; selection remains local | GET me/children | No self-link/add/remove-child API; must not fabricate backend relationship |
| busCode/plateNumber/conductorName/conductorPhone | Bus and scoped conductor user/assignment | Join snapshot IDs | GET me/snapshot | Authorization/exposure review G17 |
| direction/isRunning/routeTime | TripTemplate.trip_type/scheduled_departure_time; TripSession.status | Running iff ongoing; display local template time | GET me/snapshot | No date-based start enforcement |
| BusSimulationState.progress/headingDegrees; routeProgress; BusStopMarker.mapX/mapY | Live latitude/longitude; heading where exposed | Geographic projection needs real coordinates; normalized viewport fractions cannot convert to lat/lon | GET events parent snapshot | Parent SSE has no heading/progress; simulation is not tracking |
| etaMinutes/secondaryEtaMinutes/lastUpdatedLabel | Eta.remaining_seconds/calculated_at; BusLiveState.connection_status | Ceiling minutes for running, online trip with eligible ETA | GET me/snapshot | Only fresh upcoming ETA is returned |
| studentStatus/statusTime/statusClockTime | Attendance.status/boarded_time/deboarded_time/absent_time | NOT_PICKED_YET→pending; PICKED→boarded pickup; DROPPED→deboarded drop; ABSENT→absent. Format ISO for display | child status; SSE status/version | SSE lacks action timestamp; no picked state during drop; business-rules distinction applies |
| AttendanceRecord.date/day/pickedTime/droppedTime/isAbsent | Attendance and trip sessions | Snapshot includes scoped attendance; group by explicit trip direction when rendering history | GET me/snapshot | Dedicated history pagination/reporting missing P09 |
| selectedStop; BusStopMarker.name/scheduledTime/baseEtaMinutes | ParentStopSelection.route_stop_id/trip_template_id/student_id | Use route-stop UUID and active assignment | GET me/snapshot; PUT me/children/{id}/stop | Changes ETA target only |
| ChildNotificationPrefs.busStarted/busNearStop/picked/dropped/absent | NotificationPreference *_enabled and near_stop_minutes | Use server values when present | GET me/snapshot; PATCH me/children/{id}/notification-preferences | Defaults parity, enforcement and push remain open P03/P12 |
| SafeRideNotification.id/prefKey/type/title/message/childId/childName | Notification.id/notification_type/title/message/student_id | type label→stored enum; childName joined from authorized child cache | GET notifications | Only picked/dropped/absent produced; bus_started/bus_near_stop not produced |
| SafeRideNotification.time/isRead | Notification.created_at/read_at | Format created_at; isRead iff read_at non-null | PATCH notifications/{id}/read | Local dismiss/clear/read-all/undo have no equivalent P13; do not delete server inbox silently |

Cache children and last authorized server snapshots by account+school+student, with stale/unavailable indication. Theme, AMOLED setting and selected child remain local. Server must own relationships, stop selections, notification preferences/read status, attendance and ETA when endpoints exist. No local app behavior is changed in this step.

Use the latest attendance-backed session per child. An undo restores pending. When an ongoing row disappears from SSE, reload child status for completion. Compare versions within a trip and student only.

## Step 10 server mapping

Use verified child status and parent state only. Hide null tracking fields. Map location_freshness and tracking_available separately from connectivity. [Field semantics](../gps-connectivity-contract.md). Client adoption remains unverified.

## Step 11

Use child status and state for the selected or assigned stop. Display only fresh estimated_arrival_at. [Server fields](../eta-contract.md). Client adoption remains unverified.

Step 12 backend mapping — consume state and refresh with [authenticated recovery](../realtime-contract.md). Client integration is separate.



Step 17 supersedes the proposed OTP status above. Both six-digit routes exist and return 503 outside an isolated delivery harness. The debug Oakridge exception remains. See [notification presentation](../notification-contract.md).
