# Shared business rules

Source: `src/api.js`, `src/app.js`, `src/config/database.js`, migrations 001–021. OpenAPI is the operation/field reference; the dictionary is the storage reference. Statements marked PLANNED are requirements for later integration, not current capabilities.

## Identity and tenant authorization

Backend UUIDs identify schools, students, users, memberships, buses, routes, stops, route-stop relationships, templates and sessions. GPS/audit row IDs are bigint strings; bus live state uses `(school_id,bus_id)`. Keep `school_code`, `admission_number`, `school_bus_number` (not a backend `bus_number` field), `route_name` and `stop_name` separate. Names are not unique route/stop keys. User ID is not membership ID. A template is not a running session.

Integration mapping must retain `(authenticated school UUID, local entity type, local ID) → backend UUID` as an explicit association after verified server lookup/provisioning. Admission and bus numbers can aid school-scoped reconciliation; do not auto-link by name, viewport position, username, `COND-*`, Room Long or `EVT-*`. Ambiguous matches require resolution. This step migrates nothing.

The bearer session determines school and user context; the highest-priority active membership determines role: school_admin, then fleet_manager, then conductor, then parent. Each request uses transaction-local app.school_id/app.user_id. Client school_id is never an independent authorization source. Generic CRUD rejects school_id as unsupported; login accepts a school_code only together with verified credentials/membership. Composite FKs enforce school/route relationships. Global users and schools have restricted column grants, not tenant RLS. Device tokens/session records use user RLS; session lookup is a restricted SECURITY DEFINER function. Auth sessions have NO FORCE RLS for that lookup.

See [Permission matrix](permissions.md) for endpoint and object scope. Conductors need a current bus assignment and trip starter ownership. Parent child data requires an active verified link and an active student. School context always comes from the session.

GET /me/snapshot uses a read-only repeatable-read school transaction and filters authorized history in SQL. With limit (1–200) or offset (0–9999999), page completed sessions by newest start and descending UUID, with their attendance. Active sessions remain present on each page. Offset alone selects 200 completed sessions. Omit both for legacy full authorized history. Conductor rosters follow authorized sessions and currently assigned templates. Parent sessions follow linked child attendance; live state follows the active trip and ETA is scoped to relevant stops. Stop selections and preferences follow the same child scope. The inbox is recipient-only.

## Authentication and errors

POST `/auth/login`: `{email,password,school_code,device_id}`; nonblank trimmed strings, email lowercased, school code case-sensitive. Returns `{token,expires_at,user_id,school_id,role}` with HTTP 200. Production rejects Oakridge demo credentials and sessions. Oakridge parent sessions require the same isolation as challenge issuance. Password login accepts school administrators, fleet managers and conductors. Parent membership is rejected. Provisioning requires 12-character password; login does not enforce that length. Production parent verification and SMS OTP remain planned. The demo request and verification routes require the Node test runner, test mode, the loopback test database and ENABLE_OAKRIDGE_DEMO_OTP=true and are scoped to the designated demo school/phone. Challenges expire in five minutes, are throttled per child, track attempts, and are consumed after verification against an active verified parent relationship. The challenge response reports sms_sent=false. Password login allows ten attempts per source IP per minute per process. Temporary-password issuance is absent.

Use `Authorization: Bearer <opaque token>` on protected requests, including SSE. The token is stored as a SHA-256 digest and expires after seven days. Logout revokes the session. Protected requests validate account, school and membership activation. SSE repeats checks between snapshots. /me returns {userId,schoolId,role,sessionId}. Conductor credential reset is available to school administrators and revokes school sessions. Self-service recovery, refresh, membership switching and device registration remain planned.

Normal error shape: `{error:{code,message}}`; no field-level error array or request ID. Success creates also use 200. Known errors:

| HTTP | Code / condition |
|---|---|
| 400 | INVALID_INPUT, INVALID_JSON; DATABASE_ERROR for FK 23503, CHECK 23514 or invalid text 22P02 |
| 401 | INVALID_CREDENTIALS on login; UNAUTHORIZED for absent/invalid/revoked/expired token or inactive membership |
| 403 | FORBIDDEN for role or object-ownership denial |
| 404 | NOT_FOUND for explicit record lookups or unmatched route; list joins instead often return [] or null |
| 409 | CONFLICT for version/lifecycle/undo rules; DATABASE_ERROR for uniqueness 23505 |
| 413 | PAYLOAD_TOO_LARGE when JSON exceeds 1 MiB |
| 500 | DATABASE_ERROR / `Server error` for unexpected failures, runtime DB unavailability, NOT NULL 23502, trigger P0001 and other unmapped DB exceptions |
| 503 | SERVICE_UNAVAILABLE when API DB settings missing; health/database separately returns `{status:"error",database:"not_configured"|"unavailable"}` |

Malformed JSON is checked before auth. HTTP sync success may contain individual `{id,ok:false,code,message}` without status/error wrapper. Login rate limits return 429. Management collections validate limit, offset and supported filters. Legacy history/event lists cap at 200; notifications at 100; other limits are operation-specific. Step 5 should normalize missing-field/DB outage errors and object permissions without weakening sanitization.

## Time and units

All authoritative stored timestamps are timestamptz (instants, normalized internally by PostgreSQL; not formatted local clocks). node-postgres Date JSON emits ISO 8601 UTC `Z`. Display in Asia/Kolkata (UTC+05:30); schools.timezone defaults to Asia/Kolkata. Do not claim the DB session TimeZone setting is UTC; representation is distinct from storage. Attendance requires a real calendar day, hour 00–23 and ISO timestamp with Z or an explicit offset. Direct and queued new marks and corrections must be captured at or after trip start and no more than 60 seconds ahead of the server. Matching authorized retries remain idempotent. GPS also requires an explicit zone and valid calendar date. Clock strings and day labels cannot reconstruct an instant without date/timezone; do not guess historical timestamps.

Device time: attendance_events.device_recorded_at, attendance.recorded_at, GPS device_recorded_at; capture in device clock. Server receipt: event/GPS server_received_at and attendance.server_received_at. Server creation: created_at; updates: updated_at. boarded_time/deboarded_time/absent_time use server transaction now(), not device time. Trip start and end use the server clock after locking. ETA estimated_arrival_at is future server-time estimate; calculated_at is calculation time. Live last_location_at is device time, last_heartbeat_at is server receipt time. Trip-session last_location_at exists but this API never maintains it. Equal timestamps do not establish event order.

| Quantity | Canonical unit / behavior |
|---|---|
| Latitude/longitude | Decimal geographic degrees, [-90,90]/[-180,180]; six fractional digits in storage |
| Speed | speed_kmh, kilometres/hour; Android m/s must multiply by 3.6 when integrated |
| Heading | Degrees [0,360); normalize negative UI headings before submission |
| Accuracy | accuracy_meters, metres |
| Distance | No persisted route distance field; ETA proximity uses metres. UI km strings are display-only; metres ÷ 1000 for km |
| ETA duration | remaining_seconds integer seconds; display minutes derived (suggest ceiling), never store the formatted result |
| Inter-stop duration | average_travel_seconds_from_previous_stop, nonnegative integer seconds; first defaults zero |
| Parent near-stop threshold | near_stop_minutes, positive integer minutes; different from ETA seconds |
| Stop order | stop_sequence positive integer; roster snapshot preserves assigned order |
| Route progress | No canonical ratio/percentage column or API. UI fractions/percentages and map x/y are simulation/presentation, not coordinates |

PostgreSQL numeric and bigint are JSON strings in actual responses; clients must parse decimals intentionally. OpenAPI reflects this, rather than pretending latitude/speed responses are JSON numbers. Request examples use numeric values; GPS rejects coercion.

## Lifecycle and assignments

Template departure time is nullable school-local PostgreSQL time without a timezone. Operating days default to Monday–Friday; the demo convention uses 0 for Sunday through 6 for Saturday. The check requires 1–7 values and allows duplicates. These fields neither start a trip nor gate a manual start. Parent stop and preference writes require an active verified child link. The stop trigger also requires an active template assignment and a stop on that route. The preference write inserts defaults before applying the allowed fields. Demo reset requires a demo administrator bearer and explicit confirmation. It clears selected operational data, revokes other demo sessions and writes an audit event.

Template trip_type is pickup/drop, with is_active boolean. Templates support local scheduled_departure_time, operating_days and an optional conductor_user_id. Calendar dates remain outside template scheduling. Session status is ongoing/completed only. Starting snapshots template name/type, active student assignments, route-stop sequence and initializes pending attendance/upcoming stops. New rosters cannot exceed bus capacity or contain a student on another ongoing trip. A conflict rolls back the complete start with 409. An inactive historical starter does not prevent an active authorized ender from closing a trip. Only one ongoing session per `(school_id,bus_id)` is permitted, including concurrent starts. A duplicate active bus returns 409. Only the same authorized starter and template receive active_trip with its roster. After completion another start creates a new session. End is idempotent for an already-completed session and clears active_trip_session_id by trigger; it does not erase last GPS or ETA.

A current conductor bus assignment is active, has started and either has no end or ends in the future. Fleet management writes require school_admin. Connectivity derives from the heartbeat age.

## Attendance, corrections and ordering

Stored statuses: pending, boarded, deboarded, absent. Pickup permits pending → boarded or absent; drop permits pending → deboarded or absent. A drop session is not a boarded-then-deboarded workflow. Non-undo actions require pending; expected_version must equal numeric row.version. Each accepted event atomically increments version by one with append-only matching history. Initial version is zero. No direct attendance PATCH exists.

| Local display | Stored interpretation |
|---|---|
| Pending / Yet to Board / Not Picked Yet | pending (drop wording may be misleading) |
| Boarded / Picked / Present (Boarded) | boarded for pickup |
| Deboarded / Dropped | deboarded for drop |
| Absent | absent |
| Present | Ambiguous alone; derive from trip type only if original action semantics are known. Never create a `present` state |

Undo must target the latest server attendance-event UUID (or resolve its client UUID on the same trip and student), must not target an undo, and returns pending. Only one undo per target event; matching expected_version required. A correction requires undo then a new eligible mark while ongoing, with a new UUID and updated version for each. Completed-trip corrections are unsupported. Current conductor forceOverride-to-absent and arbitrary previous-state undo are broader than backend behavior: retain the UX requirement in the gap register; do not silently remove it or pretend it is supported.

Order by resulting_version per attendance record. The event list sorts by server_received_at descending. A duplicate response requires authorization for the trip and matching actor, roster student, action, expected version, resolved undo target and device timestamp at millisecond precision. Retries include current attendance and the original event. Re-use that conflicts with persisted data returns 409. Notifications follow active verified links and preferences. Undo does not retract notifications.

## Offline protocol

POST `/sync` accepts `{events:[...]}` with 0–100 entries, JSON body <=1 MiB. Only type=attendance/location. Each has trip_id; attendance has student_id, client_event_id UUID, action, expected_version, device_recorded_at, optional undo_of_event_id. Location has client_location_id UUID, coordinates, device_recorded_at and optional numeric telemetry. Payload is flattened into each entry, not a nested payload property. Trip starts/ends are not sync event types.

Each event runs in its own transaction. Only applied and duplicate acknowledge delivery. A failed attendance item blocks later attendance for the same trip/student within that batch. Keep dependencies in order across batches. Completed sessions reject new attendance for reconciliation, including delayed in-trip marks. See the [offline contract](offline-sync-contract.md) for the decision still needed and retry rules.

Future client retry policy (PLANNED client behavior): persist immutable event UUID and full payload, retain local optimistic state separately from server-confirmed state, back off on transient network/500/503 failures, reauthenticate on 401, stop blind retries on 400/403, and fetch roster/latest events on 409. Do not overwrite server versions or regenerate UUID on ordinary retry. A corrected replacement is a new explicit action. Serialize events for each trip/student; location samples can arrive out of time order. No server retry timer or retry-after field exists. The conductor backend queue sends UUID events to /sync and removes entries with successful per-item acknowledgments. The dashboard simulated queue is local. Conflicted conductor events remain pending; no user-facing conflict recovery was verified. Queue compaction must not erase acknowledged history or action dependencies.

## GPS, progress and ETA

[Server ETA](eta-contract.md) governs progress, destination configuration and freshness. Direct route-stop edits conflict with ongoing route use. Stop reordering keeps existing trip sequences.

GPS uses durable (school_id,bus_id,client_location_id) uniqueness and a school-wide UUID check shared with attendance. Matching uses the trip, device instant, coordinates and optional telemetry at storage precision. Completed trips accept only in-trip history. Out-of-order, equal-time, future and expired samples do not update live coordinates, heartbeat or ETA. Only direct newer fresh samples advance heartbeat using server receipt time. Existing heartbeat cannot regress.

Fresh online GPS confirms only the next unambiguous stop. Sum configured inbound durations with the estimated remaining fraction of the current segment. Zero duration is unknown.

ETA uses the selected trip stop or roster fallback. Completed, stale and offline estimates are withheld. Staff state and fleet/live expose progress in trip order.


## Step 7 management rules

Management mutations require school_admin. Fleet Manager reads permitted master data and conductor profiles. Parent links, guardian contacts, school settings, imports and exports require school_admin. Every write derives school_id from the authenticated membership. Successful writes use HTTP 200 and append an audit record in the same transaction.

Collection GETs accept limit 1–200 and offset 0–9999999, defaulting to 200 and zero. Text search q is available on students, buses, routes, stops and trip templates. UUID relationships, boolean flags, class_name, section and trip_type have resource-specific equality filters. Unknown query keys fail with 400. Lists retain array responses. Stable ordering includes UUID as a tie-breaker.

Use PATCH is_active=false to archive students, buses, routes, stops, templates, parent links and assignments. Guardian access is removed with is_authorized=false. Route-stop archival retains the UUID referenced by historical rosters. Active student assignments prevent route-stop archival. Stop deactivation requires archiving active route-stop links first. Relationship identity fields are immutable. Student assigned_route_stop_id may change within its template route.

Management mutations and trip creation take a per-school transaction lock. Ongoing trips block bus deactivation/capacity changes, participating student deactivation, staff changes (except the audited extension below), template changes, route deactivation and stop coordinate changes. Route order changes affect future definitions. Existing trip_stop_progress and trip_session_students snapshot sequences retain their values. A historical template requires a replacement to change bus, route or trip type.

Staff assignments use half-open effective intervals. Overlapping active intervals for the same conductor or bus conflict. Reassignment atomically archives the old row and creates a replacement. Conductor profiles and credential changes require an identity exclusive to that school's conductor membership because users are global. Membership deactivation revokes the school's sessions, and reactivation cannot revive them. An ongoing trip blocks conductor deactivation. During an ongoing trip the administrator may PATCH only assigned_until to extend the unarchived starter assignment that covered the exact trip start, including after expiry. Use a later future end or null. Overlap rules still apply. Access requires a current assignment even during recovery. A conflicting relief shift requires fleet or school staff to operate or close the trip. Before removing a named assignment or deactivating a named conductor, change or clear the conductor on each affected active template. A supplied reset password must contain 12–1024 characters. Hashes and credentials are excluded from responses and audit JSON.

Active template assignments for active students must fit the bus. Student imports reserve seats across the whole preview or commit batch. Templates validate active bus, route and conductor relationships. A named conductor must have an unexpired assignment to that bus. Matching departures on intersecting weekdays conflict for the same bus or conductor. No duration-based overlap rule exists in current requirements, so this step checks equal departure times. Weekdays use Sunday=0 through Saturday=6 and must be distinct.

POST /student-import accepts 1–100 JSON rows and optional preview. Each row contains student fields and optional guardian and assignment objects. Admission duplicates are rejected within the batch and against school records. Errors identify one-based row numbers. Preview returns 200 without writes. A rejected commit returns 400 with imported=0. Valid commits create all related rows and audits transactionally. Files continue to be parsed by the frontend.

GET /school/export/{resource} supports students, buses, conductors, attendance and trips with bounded pagination. Attendance and trip exports accept inclusive from and exclusive to timestamps. Clients must fetch successive pages and apply presentation filters. Concurrent edits between page requests can shift offsets, so a multi-page export is not a database snapshot.

School settings expose existing school_name, address, coordinates and IANA timezone. School code and administrative activation are excluded from this edit contract. Feature controls and their boundaries are mapped in the School Dashboard mapping.

## Step 7.1 feature precedence

The authenticated session selects the school, role and application. Existing account, membership, resource ownership and RLS restrictions always apply. Feature flags only restrict operations within that authority. School admin maps to schoolDashboard, conductor to busApp, fleet_manager to fleetManager and parent to parentApp.

GET and PATCH /school/features expose flat category.permission and category.appPermissions.application booleans. Every editable key defaults to true. An all-off application set or all-off configurable permission set disables a category, following computeCategoryState. A disabled target application suppresses its category for that role. Within an enabled category, a matching individual value takes precedence over the school default. The dashboard resolves individual values separately from application gates. The server applies those gates first to preserve explicit category restrictions. The locked disabledAccountBlock and featureControlSecurity protections always apply.

GET and PUT /school/features/{type}/{id} read or replace a school-owned entity's overrides. Use student UUID for student and membership user UUID for conductor or fleetManager. PUT accepts only editable short permission keys with boolean values. Values equal to the current school default are omitted on save. An empty object restores inheritance. Stored values survive subsequent school default changes until replaced. Reads return overrides and effective flags. School transaction locking serializes policy changes and audit insertion. GET /me/features returns effective feature flags for the caller. Parents must supply student_id for an active verified child. Effective flags alone never authorize access.

Endpoint gates apply to management operations, operational reads, trip controls, attendance and GPS submissions including sync. Snapshot lists are filtered and SSE refreshes policy on each poll. Disabled GPS or ETA fields are withheld or nulled. Attendance notification creation checks both the school notification policy and student notification permission. Presentation, device dialer behavior and the choice of which child to show when multipleChildren is disabled require client integration. No rule selecting a preferred child or enforcing telephone calls exists in the backend requirements.

### Trip recovery and history

GET /trips accepts status, bus_id, started_by_user_id, trip_template_id and zoned ISO from (inclusive) and to (exclusive) on started_at. Trip and event pages use limit 1–200 and offset 0–9999999. Fetch the authorized roster for attendance versions. Completion retains unresolved pending rows. After completion only matching retries are acknowledged. Step 9 should reconcile late events against server versions and route unconfirmed changes for authorized review. Device time alone cannot authorize a historical edit.

[GPS rules and thresholds](gps-connectivity-contract.md) apply across REST, sync and SSE.

Step 17 preserves prior notifications on undo and records pending corrections under the [notification contract](notification-contract.md). See [parent authentication](parent-authentication-contract.md) for current OTP constraints.
