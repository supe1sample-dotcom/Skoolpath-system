# Fleet Manager integration in Step 15

LoginScreen → FleetViewModel → FleetRepository → BackendApi. Android Keystore seals the account token. GET /me/features and GET /me/snapshot determine visible school data. FleetSnapshot converts server UUIDs into local display keys only. POST /trips and POST /trips/{id}/end use original UUIDs. PATCH /notifications/{id}/read is recipient scoped. Master data edits, conductor credential resets and alert deletion remain unavailable.

MapScreen uses /fleet/live for status, GPS and server ETA. A schematic scales latitude and longitude to the viewport. RecordsScreen uses paginated completed trips and historical resource snapshots. A conflated refresh channel handles /events data frames, reconnect and a 30-second fallback. No Android runtime certification yet.

## Historical mapping before integration

# Fleet Manager mapping

Sources: `fleet manager/.../data/local/FleetEntities.kt`, `FleetPreferences.kt`, `data/repository/FleetRepository.kt`, `ui/viewmodel/FleetViewModel.kt` and route/trip forms. Endpoints relative to /api/v1. Room Long IDs and generated COND codes are local identity only.

The Android BackendApi defines staff auth and snapshot/cache methods. Current FleetRepository management flows use local storage; an adapter method alone does not establish an integrated UI. Server template schedule and manager snapshot are available, and generic mutations require school_admin.

| Local model/field → | Canonical backend → | Conversion / authority | Source endpoint | Unresolved gap |
|---|---|---|---|---|
| signIn schoolCode/username/password | LoginRequest school_code/email/password/device_id | Resolve email, acquire bearer session and active fleet_manager membership | auth/login; me; auth/logout | Local sign-in/session is not backend authentication |
| BusEntity.id/schoolId/busNumber/registrationNumber/capacityCount | Bus.id/school_id/school_bus_number/registration_number/capacity | Persist explicit Long→UUID association; school from actor, no prefix parsing for identity | GET buses | POST/PATCH buses require school_admin, fleet writes not allowed P07 |
| status/isStaleGps/lastGpsTime | connection_status/last_location_at/last_heartbeat_at | Online/Offline are connectivity labels; use timestamps and configured heartbeat window. Inactive has no connectivity equivalent | GET fleet/live | Staleness of coordinates differs from heartbeat; bus is_active operational flag distinct |
| maintenanceStatus/lastUpdatedBy | PLANNED metadata; updated_at exists | Do not encode maintenance into is_active or audit actor | None | P15 maintenance and actor fields absent |
| conductorName/currentTripName/currentTripType/boardedCount | StaffAssignment + User; active TripSession; Attendance aggregation | Join UUIDs; counts derived from roster state and pickup/drop semantics | staff-assignments; trips; roster | No staff directory profile; live payload lacks names/counts |
| etaText/mapXFraction/mapYFraction | Eta + real live coordinates | Format seconds/arrival; project lat/lon into map; simulated fractions are not geographic | fleet/live; trips/{id}/eta; events | Use school_eta and eta_availability; simulated countdown must not replace server ETA P10 |
| ConductorEntity.id/fullName/username/phone/status/conductorCode | User.id/full_name/email/phone_number; Membership.is_active | Explicit Long→user UUID; username may not be email; COND code display-only; Active/Disabled should refer to membership, not global account by default | POST users admin-only | No conductor list/update/disable/reset endpoint; phone not accepted by provisioning P05/P06 |
| currentTrip/previousTripsSerialized | TripSession + StaffAssignment | Compute from authorized server records; pipe-delimited names not relationships | GET trips; staff-assignments | No conductor profile/history projection |
| syncAssignmentsForNames busNumber/conductorName | StaffAssignment.bus_id/user_id; template.bus_id | Resolve UUIDs, retain effective dating; never match only names | GET staff-assignments; admin POST/PATCH | Fleet writes unauthorized; assigned_from future-date handling gap |
| TripEntity.id/name/tripType/activeRoute/busNumber/conductorName | TripTemplate.id/trip_name/trip_type/route_id/bus_id plus assignment | Separate template/session UUID; lowercase type; resolve route/bus/staff | GET trip-templates/routes/buses/staff-assignments | Display names and Room IDs cannot be used as server IDs |
| scheduledTime/status | TripTemplate.scheduled_departure_time/operating_days/is_active; TripSession.status | Local schedule is template intent; ongoing/completed are session states | GET me/snapshot; POST trips; POST end | Local Fleet UI persistence, fleet write permission and calendar rules P08 |
| TripRecordEntity.date/startTime/endTime/duration/tripName/tripType/busShortNum/conductorName/status | TripSession timestamps/name/type/bus/starter | Derive date/time/duration from instants, not formatted strings; join names | GET trips | Limit 200, no date filters; no full export |
| AlertEntity.type/priority/busNumber/tripName/inactiveFor/timeText/isRead/isAcknowledged | Notification.notification_type/bus_id/trip_session_id/created_at/read_at | Only matching notification kinds map; display inactivity derived from telemetry | GET notifications; PATCH read | No priority/ack field or staff alert producers; local delete/ack unsupported P13 |

Cache Room snapshots, local navigation/theme/offline preference and display formatting. Server owns fleet identity, assignments, session/roster and telemetry. Existing local bus deletion, conductor management and scheduling need explicit API permission/design before integration; do not elevate a fleet_manager token in the client. See G08/G09/G14.


## Step 7 endpoint availability

GET /staff?role=conductor and GET /conductors/{id} provide scoped conductor profiles. Resource collections support detail reads, filtering and bounded pagination. Trip templates include optional conductor_user_id, local departure time and distinct weekdays. School administrators can create and edit the same authoritative records through the management API. Fleet Manager master-data writes remain denied. Its local bus, staff and template mutation screens require a future authorization decision and adapter integration.

GET /trips returns duration_seconds, resource_snapshot and permitted attendance_totals. Filter by status, bus_id, trip_template_id, started_by_user_id and started_at range using from and to. Page events with limit and offset.

## Step 10 server mapping

Use fleet/live. Interpret connection_status only with tracking_active. Map location_freshness and tracking_available separately from connectivity. [Field semantics](../gps-connectivity-contract.md). Client adoption remains unverified.

## Step 11

Use fleet/live stop_etas and school_eta. Match staff state by trip and route stop. [Server fields](../eta-contract.md). Client adoption remains unverified.

Step 12 backend mapping — consume state and refresh with [authenticated recovery](../realtime-contract.md). Client integration is separate.
