# School Dashboard mapping

## Step 13

src/store/backend.ts handles authenticated REST, sessionStorage, school hydration and SSE. TransitContext.tsx owns confirmed state. Preferences use skoolpath_preferences. src/store/management.ts maps students, guardian contacts, buses, conductors, assignments and templates. TransportSettings.tsx handles parent links, trip assignments, durations and destinations. GET /school/dashboard-config supplies overrides and destinations. GET /me/features supplies effective permissions. Import uses /student-import up to 100 rows at a time. Export checks /school/export/{resource}. Live markers use projected fresh coordinates. TripRecords reads session history and stop progress. Same-origin proxy requires no CORS exception.

## Historical gaps before Step 13

Current OpenAPI and implementation above supersede the following earlier demo mapping.

Sources: `school-web/src/types/transit.ts`, `store/TransitContext.tsx`, `TelemetryContext.tsx`, `featurePolicies.ts`, `utils/excel.ts`, AuthPages, RoutesPage and import/export pages. Backend snapshot hydration coexists with local persistence. Endpoints relative to /api/v1.

The backend demo login flow calls staff login and loads /me/snapshot. The projection derives Active from an ongoing session, scheduledTime from the local template time, and date from the current day in the school timezone. Backend-mode state disables simulated telemetry/offline attendance. Local management, import/export and Feature Management do not imply server writes.

| Local model/field → | Canonical backend → | Conversion / authority | Source endpoint | Unresolved gap |
|---|---|---|---|---|
| AuthState.isAuthenticated/schoolCode/username/rememberMe | LoginRequest school_code/email/password/device_id; Actor | Server session and school_admin role determine authority; local flag never authorizes | auth/login; me; logout | Reset/forgot-password unsupported; browser bearer storage/security TBD P06 |
| AdminProfile.name/role/email/phone/initials; SchoolProfile | User + Membership; School | initials derived; school_id backend UUID | me returns actor only | No full profile/school update API P05/P15 |
| Student.id/school_id/name/adm/grade/section | Student.id/school_id/full_name/admission_number/class_name/section | Rename in adapter; UUID identity; empty section normalized deliberately to null or text | GET/POST students; PATCH students/{id} | Null handling and local synthetic IDs require mapping |
| Student.bus/stop/parent/phone | StudentAssignment + TripTemplate.bus_id + RouteStop + ParentStudentLink/GuardianContact | Resolve scoped UUID relationships; one label cannot represent multiple assignments/guardians | student-assignments; parent-links; trip-templates; route-stops | Guardian-contact CRUD/read and parent user directory absent |
| Bus.id/number/reg/capacity | Bus.id/school_bus_number/registration_number/capacity | Rename fields; server UUID | buses CRUD subset | DELETE absent; inactive flag only soft-disable |
| Bus.device/status/location/etaMinutes/x/y/lastPing/telemetrySource | BusLiveState + Eta; Bus.is_active separate | Online/Offline map connectivity; Inactive ambiguous. Parse decimal lat/lon, render map; never convert UI x/y into GPS | fleet/live; trips/{id}/eta; events | Device/location-label metadata absent; simulated telemetry not real |
| Conductor.id/name/phone/bus/status/history | User.id/full_name/phone_number; Membership; StaffAssignment; sessions | Active/Disabled refers membership intent; bus label resolved to UUID; history from sessions | users POST; staff-assignments; trips | No conductor list/update/disable/phone endpoint P05 |
| FleetManager.id/name/phone/email/zone/status | User + role=fleet_manager membership | UUID user distinct membership ID; scope active status intentionally | users POST | Zone absent; membership management absent |
| RouteInfo.id/name/stops | Route.id/route_name; RouteStop + Stop | Nested local stops split into Stop then ordered RouteStop; preserve separate stop vs route-stop UUID | routes; stops; route-stops | No transactional nested CRUD; route_name not unique |
| RouteStop.name/timeOffset/distanceKm/x/y | Stop.stop_name; average_travel_seconds_from_previous_stop | Establish whether timeOffset is cumulative before differencing into integer segment seconds; source real coordinates separately | stops; route-stops | distanceKm and viewport x/y no canonical storage; do not infer coordinates |
| RouteInfo.type/bus/assignedTrips/distanceKm/color | TripTemplate.trip_type/bus_id/route_id; derived counts | Route type derived from associated pickup/drop templates; color presentation | trip-templates; routes | No route-level type/bus/distance/color fields |
| Trip.id/name/type/route/bus/conductor | TripTemplate + StaffAssignment + separate TripSession | UUID associations; Pickup/Drop lowercased; template ID is never session ID | trip-templates; trips; staff-assignments | Local single Trip model conflates lifecycle |
| Trip.status/scheduledTime/date | TripSession.status; TripTemplate.scheduled_departure_time; school.timezone | Backend snapshot maps ongoing to Active; slices HH:mm and derives current school-local date | GET me/snapshot | Calendar date is display-only P08 |
| AttendanceRecord.id/studentId/adm/name/grade/section/bus/date/status/time | Attendance.id/student_id + Student + session/bus + timestamps | Record ID is attendance UUID; Present (Boarded)→boarded pickup; Yet to Board→pending; Absent→absent; add deboarded representation | roster; attendance-events | Daily local records lack trip_session_id/version; drop and correction mismatch P11 |
| OfflineAttendanceMutation.id/school_id/studentId/date/status/time/queuedAt; synced | SyncAttendance UUID/session/student/action/device time/expected_version | Preserve event UUID, use queue instant with explicit offset only when actual capture time; acknowledge individually | POST sync | No trip ID/version; local sync flips flags without backend; G04 |
| Import/export rows and local ID creation | Validated Students/Buses/Routes/Assignments datasets | Resolve school IDs server-side, validate references and report row errors; do not create records from display labels blindly | Current individual CRUD only | No bulk/import/export endpoint; list cap means incomplete export P14 |
| HistoricalAlert.title/desc/bus/date/time/type | Notification.title/message/bus_id/created_at/notification_type where semantically equal | Render server notifications; telemetry alerts need separate producer | notifications; read | AlertType list much broader than backend producer; P13 |
| FeaturePolicyCategory/appPermissions/permissions/lastUpdated/updatedBy; IndividualFeatureOverride | FeatureManagement PLANNED | No API conversion yet. entityId must eventually map to canonical entity UUID; UI policies are not server authorization | None | No tables, precedence/versioning/audit or enforcement P04 |
| AccountPreferences and theme/navigation/toasts | Local presentation preferences; backend policy only when defined | Keep darkMode and UI state local; telemetryStreamEnabled is user UI choice, not permission | None | delayAlerts/dailySyncSummary and simulateOfflineAttendance have no server feature |

Cache normalized server snapshots by authenticated school/user; keep UI selections, theme, toasts and pending drafts local. Server must own all shared data, policies, relationships and confirmed attendance. Do not let localStorage school_id, feature toggles or simulated telemetry authorize requests. Local import/export remains demo functionality until bounded complete server workflows exist.


## Step 7 management mapping

The management endpoints now support detail GETs, bounded collection search/filter/pagination, guardian contacts, parent directories and links, conductor profile and membership lifecycle, transactional staff reassignment, ordered route stops, template conductor selection, school settings, student import and paged exports. Existing local UUID/label adapters and frontend calls still need integration.

| Existing control or workflow | Backend capability | Remaining application work |
|---|---|---|
| Student management, guardian and transport fields | students, guardian-contacts, parent-links, student-assignments | Resolve bus, route, stop and template UUIDs |
| Conductor create/profile/disable/reset | POST users with conductor role, staff directory, conductors/{id}, reset-credential | Submit administrator credentials and approved new password |
| Bus/route/template editors | Existing collections with validated mutations and detail reads | Map UUID relationships and separate connectivity from is_active |
| Route reorder/removal | PUT routes/{id}/stop-order and PATCH route-stops/{id} is_active=false | Submit all active route-stop UUIDs in order |
| School profile | GET/PATCH school/settings | Use canonical field names |
| Spreadsheet preview/commit | POST student-import with preview and up to 100 JSON rows | Parse file, map headers, resolve relationships, display row errors |
| CSV/Excel export | GET school/export/{resource}, paged arrays | Fetch all pages and format columns/file |

### Feature controls

GET/PATCH school/features uses flat category.permission boolean keys. Missing keys default to true. Only the following controls are supported by the backend in Step 7.

| Dashboard control keys | Enforcement |
|---|---|
| schoolDashboard.studentManagement | Student, guardian, parent-link and student-assignment management endpoints and imports |
| schoolDashboard.busManagement | Bus management endpoints and bus export |
| schoolDashboard.conductorManagement | Staff assignments, directory, conductor profile/reset, account creation and conductor export |
| schoolDashboard.tripManagement | Route, stop, route-stop and template management plus trip export |
| schoolDashboard.administrativeSettings | School settings and administrator account creation |
| schoolDashboard.excelImportExport | Student import and school export |
| schoolDashboard.reports | School export |
| fleetManager.busManagement, conductorManagement, tripManagement | Corresponding permitted master-data reads |
| conductor.tripStart, tripEnd | Conductor trip actions |
| conductor.attendanceAccess | Conductor attendance writes |
| conductor.attendanceCorrections | Conductor undo actions |
| conductor.gpsAccess, liveGps.busAppGpsCollection | Conductor GPS writes, including sync |
| attendance.busAppMarking | Conductor attendance writes, including sync |
| attendance.markBoarded, markDeboarded, markAbsent | Corresponding attendance actions |
| attendance.editAttendance, undoAttendance | Undo actions |

These management switches restrict the named endpoints. Existing aggregate snapshots, SSE and read-only operational screens retain their Step 6 role scope. Display restrictions require future application integration. Backend response redaction for per-screen visibility is a separate remaining capability.

The locked disabledAccountBlock and featureControlSecurity controls correspond to mandatory authentication and authorization checks and cannot be disabled. Unknown switch keys are rejected. IndividualFeatureOverride, category appPermissions, parent visibility, calling, multiple-child display, notifications, ETA display, map display, history and menu policies retain future application/backend work. They are not represented as supported switches. No switch grants Fleet Manager mutation authority.

## Step 7.1 policy reconciliation

This supersedes the Step 7 switch subset above. All eight dashboard categories and their declared affectedApps are represented in the OpenAPI ManagementFeatures schema. Keys follow category.permission and category.appPermissions.application. The two locked permissions are constant in effective responses. The school controls correspond to INITIAL_FEATURE_POLICIES, computeCategoryState and isFeaturePermissionActive. The override endpoint follows ENTITY_POLICY_CONFIG and the sparse replacement behavior of saveIndividualFeatureOverrides.

| Target | Editable overrides |
|---|---|
| student | liveTracking, etaVisibility, busDetails, attendanceVisibility, attendanceHistory, notifications, multipleChildren |
| conductor | tripStart, tripEnd, attendanceAccess, attendanceCorrections, routeViewing, gpsAccess, tripHistoryAccess |
| fleetManager | fleetDashboard, liveMap, tripRecords, busManagement, conductorManagement, alerts |

The policy API stores calling and multi-child display controls. Client integration must enforce dialer availability, off-trip calling restrictions, module presentation and child-picker behavior. The dashboard does not specify a server-side preferred-child selection rule. The application gate takes precedence over individual values on the server. Full calculation and endpoint scope are documented in business-rules.md.

Use authorized attendance_totals on staff state and GET /trips, roster for individual versions and attendance-events for audit history. Completed pending rows count separately from absent.

## Step 10 server mapping

Use school-scoped fleet/live and staff state events. Map location_freshness and tracking_available separately from connectivity. [Field semantics](../gps-connectivity-contract.md). Client adoption remains unverified.

## Step 11

Use school-scoped fleet/live stop_etas and school_eta. Check progress_status and eta_availability. [Server fields](../eta-contract.md). Client adoption remains unverified.

Step 12 backend mapping — consume state and refresh with [authenticated recovery](../realtime-contract.md). Client integration is separate.
