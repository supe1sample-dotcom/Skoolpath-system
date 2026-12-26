# Conductor mapping

## Step 14 in progress

ConductorLoginScreen → ConductorViewModel → ConductorRepository.login uses school code and email. BackendApi stores a Keystore-sealed session through SessionStore. Account-keyed private queue entries carry device timestamps, trip and student UUIDs, event UUIDs and expected versions. SyncQueue.wireEvent removes local fields. readyBatch respects rejected chains and retry delays. reconcile accepts applied or duplicate by ID. Room rows are a UI projection. TripTrackingService uses active trip GPS and a 30-second heartbeat. Reconnect uses REST polling. Check the Step 14 report for actual device coverage.

## Earlier mapping before Step 14

Sources: `app files/conductor/app/src/main/java/com/example/data/local/Entities.kt`, `Daos.kt`, `ConductorPreferences.kt`, `data/repository/ConductorRepository.kt` (login, markAttendance, undoLastAttendanceAction, synchronizeNow, startTrip, endTrip, recordLiveGpsFix), `data/device/SystemMonitors.kt`. Endpoints below are relative to /api/v1. No client code changed.

The active backend repository uses staff login, cached /me/snapshot and a five-second refresh/sync loop. Trip start/end use session operations online; attendance and GPS use queued client UUIDs. Undo resolves the referenced event from queue/history. Only successful sync IDs are removed. Conflict recovery and stale-cache behavior remain open.

| Local model/field → | Canonical backend → | Conversion / authority | Source endpoint | Unresolved gap |
|---|---|---|---|---|
| login username/password; preferences schoolId | email/password/school_code/device_id; Actor schoolId/userId/role | Resolve real email and server membership; persist session securely, not local authenticated flag | POST auth/login; GET me; POST auth/logout | Local password reset/demo credentials are not backend auth (P05/P06) |
| TripEntity.id, name, type, pathId, busNumber, conductorId | TripTemplate.id/trip_name/trip_type/route_id/bus_id; StaffAssignment.user_id | Separate template UUID from returned session UUID; Pickup/Drop → pickup/drop; resolve bus number and username through associations | GET me/snapshot; POST trips | The snapshot contains route, stop and bus metadata; display order remains local |
| TripEntity.status, startedAt, endedAt | TripSession.status/started_at/ended_at | Running→ongoing; Completed→completed; Not Started means no session, not a stored status. ISO instants formatted for display | POST trips; POST trips/{id}/end; GET trips | Offline start/end queue types unsupported; templates and sessions currently conflated |
| StudentEntity.id, admissionNo, name, schoolId | Student.id/admission_number/full_name/school_id | Store backend student UUID; school derives from auth | GET trips/{id}/roster | Roster returns attendance id as id: use student_id for student identity |
| StudentEntity.stopId:Int, orderIndex | assigned_route_stop_id; RouteStop.stop_sequence / roster stop_sequence_snapshot | Explicit local stop association; do not cast Int to UUID. Keep preferred UI sorting separate | GET me/snapshot; GET trips/{id}/roster | Join stop metadata by backend ID; local ordering does not modify the route |
| AttendanceEntity.tripId/studentId/status | Attendance.trip_session_id/student_id/status | Use session UUID; lowercase enum; trip-type transitions in business-rules | GET roster; POST trips/{id}/attendance-events | Local attendance lacks server row ID/version and canonical timestamps |
| capturedTime, updatedAtMillis | device_recorded_at, recorded_at, server_received_at, updated_at | Future capture epoch milliseconds → ISO UTC; clock-only capturedTime is display, cannot safely reconstruct historic instant | attendance-events | Server mark times differ from device time |
| forceOverride; LastAttendanceAction.prevStatus/prevTime | undo_of_event_id + latest expected_version then new mark | Server undo returns pending; preserve correction intent separately | POST attendance-events action=undo | Direct marked→absent and arbitrary previous-state restoration unsupported; P11 |
| SyncEventEntity.id/idempotencyKey/action/timestamp/createdAtMillis | client_event_id UUID/type/action/device_recorded_at/expected_version | Generate stable UUID per event; action label→mark_boarded/mark_deboarded/mark_absent/undo; add session/student IDs. trip:student key is grouping, not event dedup key | POST sync | EVT/UNDO IDs invalid UUID; queue replacement loses action ordering; start/end events unsupported |
| BackendApi pending queue | Individual results.id/ok/outcome/value | Keep pending until matching acknowledged success; store server event/resulting_version; transport connectivity is not acknowledgment | POST sync | Retain failures and block dependents per the [offline contract](../offline-sync-contract.md) |
| GPS preferences lat/lng/statusLabel | LocationInput latitude/longitude/device_recorded_at/client_location_id; BusLiveState | Actual device coordinates only; persist sample UUID, accuracy metres and speed km/h when available | POST sync with type=location | In-trip history may arrive after completion with current authorization and a valid session |
| TripLogEntity.tripId/tripName/tripType/action/time/dateLabel/dayGroup/createdAtMillis | TripSession id/trip_name_snapshot/trip_type_snapshot/started_at/ended_at | Boarding→pickup, Deboarding→drop; derive day groups and Started/Ended display from session timestamps | GET me/snapshot | History follows visible bus IDs; local log IDs derive from session UUID and action |
| RoutePathEntity.id/name/stops/distance/startLabel/midLabel/endLabel/variantIndex | Route.id/route_name; RouteStop + Stop | Resolve route/stop UUIDs; distance and labels remain presentation until real model exists | No conductor-readable route directory today | Local route creation/edit not authorized backend conductor operation; no distance column |

Cache: keep Room for server snapshots, selected trip, presentation order, settings and durable pending events. Server owns assignments, roster, session lifecycle, final attendance/version and accepted GPS/ETA. Retain optimistic pending state separately. Do not reuse demo records as authoritative records or mark an entire queue synchronized. See G01/G04/G05/G09.

Restore active_trip on an authorized matching start conflict, or GET /trips?status=ongoing then GET /trips/{id}/roster. Use attendance.version from the acknowledgment even on duplicate success. Undo accepts undo_of_event_id or undo_of_client_event_id.

## Step 10 server mapping

Send current fixes directly, queued fixes via sync and live-only heartbeats during GPS loss. Map location_freshness and tracking_available separately from connectivity. [Field semantics](../gps-connectivity-contract.md). Client adoption remains unverified.

## Step 11

Submit live GPS and read fresh trip estimates in stop order. [Server fields](../eta-contract.md). Client adoption remains unverified.

Step 12 backend mapping — consume state and refresh with [authenticated recovery](../realtime-contract.md). Client integration is separate.
