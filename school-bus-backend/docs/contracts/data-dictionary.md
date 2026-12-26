# Canonical data dictionary

Verified from migrations 001–021 and read-only main and isolated-test catalogs. This replaces the incomplete legacy `docs/DATA_DICTIONARY.md` for integration work. Step 7 schema additions are included below.

## Conventions

All table columns below are actual storage fields, not a promise that an endpoint exposes them. UUID `id` is authoritative except GPS/audit bigint and composite bus-live key. NOT NULL means stored required, not necessarily client-supplied: defaults/generated values are server-owned. API SELECT * projections include null fields. Numeric and bigint PostgreSQL values serialize as JSON strings; integers/booleans remain numbers/booleans; timestamptz becomes ISO UTC. See [business rules](business-rules.md).

Role and API exposure are specified per model below and in [OpenAPI](openapi.yaml). A school-level RLS policy does not itself implement role or parent-child authorization. Client differences are centralized in the four [mappings](README.md). Composite foreign keys below enforce school and route relationships. Migration 020 adds schedule fields, demo owner reset policies and an owner-only demo exception to attendance-event append-only enforcement. Migration 021 adds tenant-restricted owner seed policies; see the migration evidence for the complete policy definitions.

## School — `schools`

Ownership: tenant root.

API / authorized roles: Login lookup, tenant profile projection and school-admin GET/PATCH /school/settings. GET/PATCH /school/features manages supported switches.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_code | text | NO | none |
| school_name | text | NO | none |
| address | text | YES | none |
| latitude | numeric | YES | none |
| longitude | numeric | YES | none |
| timezone | text | NO | 'Asia/Kolkata'::text |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |
| management_features | jsonb | NO | '{}'::jsonb |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((latitude >= ('-90'::integer)::numeric) AND (latitude <= (90)::numeric)))`
- `CHECK (((longitude >= ('-180'::integer)::numeric) AND (longitude <= (180)::numeric)))`
- `PRIMARY KEY (id)`
- `UNIQUE (school_code)`
- `CHECK ((length(TRIM(BOTH FROM school_name)) > 0))`


## User — `users`

Ownership: global identity; school authorization via memberships.

API / authorized roles: POST /users school_admin projection id/full_name/email/role; /me is actor identifiers only. GET /me/snapshot exposes a role-scoped user projection. password_hash never returned.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| full_name | text | NO | none |
| phone_number | text | YES | none |
| email | text | YES | none |
| password_hash | text | YES | none |
| is_active | boolean | NO | true |
| last_login_at | timestamp with time zone | YES | none |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `UNIQUE (email)`
- `UNIQUE (phone_number)`
- `PRIMARY KEY (id)`

## SchoolMembership — `school_memberships`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Login and per-request active membership resolution; no membership management/read API.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| user_id | uuid | NO | none |
| role | text | NO | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `PRIMARY KEY (id)`
- `CHECK ((role = ANY (ARRAY['school_admin'::text, 'fleet_manager'::text, 'conductor'::text, 'parent'::text])))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, user_id, role)`
- `FOREIGN KEY (user_id) REFERENCES users(id)`

## ParentStudentLink — `parent_student_links`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /parent-links: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| parent_user_id | uuid | NO | none |
| parent_role | text | YES | 'parent'::text |
| student_id | uuid | NO | none |
| relationship | text | NO | none |
| verification_status | text | NO | 'pending'::text |
| verified_at | timestamp with time zone | YES | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((verification_status = 'verified'::text) = (verified_at IS NOT NULL)))`
- `FOREIGN KEY (parent_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM relationship)) > 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, parent_user_id, parent_role) REFERENCES school_memberships(school_id, user_id, role)`
- `UNIQUE (school_id, parent_user_id, student_id)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- `CHECK ((verification_status = ANY (ARRAY['pending'::text, 'verified'::text, 'rejected'::text])))`

## Student — `students`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /students: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| admission_number | text | NO | none |
| full_name | text | NO | none |
| class_name | text | NO | none |
| section | text | YES | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((length(TRIM(BOTH FROM admission_number)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM class_name)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM full_name)) > 0))`
- `PRIMARY KEY (id)`
- `UNIQUE (school_id, admission_number)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`

## GuardianContact — `student_guardian_contacts`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: School-admin GET/POST /guardian-contacts and GET/PATCH /guardian-contacts/{id}.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| student_id | uuid | NO | none |
| guardian_name | text | NO | none |
| phone_number | text | NO | none |
| relationship | text | NO | none |
| is_authorized | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((length(TRIM(BOTH FROM guardian_name)) > 0))`
- `CHECK ((phone_number ~ '^\+[1-9][0-9]{1,14}$'::text))`
- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM relationship)) > 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- `UNIQUE (school_id, student_id, phone_number)`

## Bus — `buses`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /buses: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| school_bus_number | text | NO | none |
| registration_number | text | NO | none |
| capacity | integer | NO | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((capacity > 0))`
- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM registration_number)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM school_bus_number)) > 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `UNIQUE (school_id, registration_number)`
- `UNIQUE (school_id, school_bus_number)`

## Route — `routes`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /routes: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| route_name | text | NO | none |
| description | text | YES | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM route_name)) > 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`

## Stop — `stops`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /stops: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| stop_name | text | NO | none |
| latitude | numeric | NO | none |
| longitude | numeric | NO | none |
| address | text | YES | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((latitude >= ('-90'::integer)::numeric) AND (latitude <= (90)::numeric)))`
- `CHECK (((longitude >= ('-180'::integer)::numeric) AND (longitude <= (180)::numeric)))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `CHECK ((length(TRIM(BOTH FROM stop_name)) > 0))`

## RouteStop — `route_stops`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /route-stops: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| route_id | uuid | NO | none |
| stop_id | uuid | NO | none |
| stop_sequence | integer | NO | none |
| average_travel_seconds_from_previous_stop | integer | NO | 0 |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |
| is_active | boolean | NO | true |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((average_travel_seconds_from_previous_stop >= 0))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, route_id) REFERENCES routes(school_id, id)`
- `UNIQUE (school_id, route_id, id)`
- Active sequence uniqueness is enforced by route_stops_active_sequence.
- `FOREIGN KEY (school_id, stop_id) REFERENCES stops(school_id, id)`
- `CHECK ((stop_sequence > 0))`


## StaffAssignment — `bus_staff_assignments`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /staff-assignments: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| bus_id | uuid | NO | none |
| user_id | uuid | NO | none |
| staff_role | text | YES | 'conductor'::text |
| assigned_from | timestamp with time zone | NO | now() |
| assigned_until | timestamp with time zone | YES | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((assigned_until IS NULL) OR (assigned_until > assigned_from)))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id, bus_id) REFERENCES buses(school_id, id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, user_id, staff_role) REFERENCES school_memberships(school_id, user_id, role)`
- `FOREIGN KEY (user_id) REFERENCES users(id)`
- Partial index: `CREATE UNIQUE INDEX bus_staff_assignments_active ON public.bus_staff_assignments USING btree (school_id, bus_id, user_id) WHERE (is_active AND (assigned_until IS NULL))`

## StudentAssignment — `student_trip_assignments`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /student-assignments: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| student_id | uuid | NO | none |
| trip_template_id | uuid | NO | none |
| route_id | uuid | NO | none |
| assigned_route_stop_id | uuid | NO | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, route_id, assigned_route_stop_id) REFERENCES route_stops(school_id, route_id, id)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- `FOREIGN KEY (school_id, trip_template_id, route_id) REFERENCES trip_templates(school_id, id, route_id)`
- Partial index: `CREATE UNIQUE INDEX student_trip_assignments_active ON public.student_trip_assignments USING btree (school_id, student_id, trip_template_id) WHERE is_active`

## TripTemplate — `trip_templates`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /trip-templates: school_admin/fleet_manager; POST and PATCH: school_admin. Full row response.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| bus_id | uuid | NO | none |
| route_id | uuid | NO | none |
| trip_name | text | NO | none |
| trip_type | text | NO | none |
| is_active | boolean | NO | true |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |
| scheduled_departure_time | time without time zone | YES | none |
| operating_days | ARRAY | NO | ARRAY[(1)::smallint, (2)::smallint, (3)::smallint, (4)::smallint, (5)::smallint] |
| conductor_user_id | uuid | YES |  |
| conductor_role | text | YES | 'conductor'::text |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((((cardinality(operating_days) >= 1) AND (cardinality(operating_days) <= 7)) AND (operating_days <@ ARRAY[(0)::smallint, (1)::smallint, (2)::smallint, (3)::smallint, (4)::smallint, (5)::smallint, (6)::smallint])))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id, bus_id) REFERENCES buses(school_id, id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id, bus_id, route_id)`
- `UNIQUE (school_id, id)`
- `UNIQUE (school_id, id, route_id)`
- `UNIQUE (school_id, id, route_id, trip_type)`
- `FOREIGN KEY (school_id, route_id) REFERENCES routes(school_id, id)`
- `CHECK ((length(TRIM(BOTH FROM trip_name)) > 0))`
- `CHECK ((trip_type = ANY (ARRAY['pickup'::text, 'drop'::text])))`



## TripSession — `trip_sessions`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff POST/GET /trips and POST /trips/{id}/end; conductor starter restrictions as in OpenAPI.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| trip_template_id | uuid | NO | none |
| bus_id | uuid | NO | none |
| route_id | uuid | NO | none |
| started_by_user_id | uuid | NO | none |
| ended_by_user_id | uuid | YES | none |
| resource_snapshot | jsonb | YES | none |
| trip_name_snapshot | text | NO | none |
| trip_type_snapshot | text | NO | none |
| status | text | NO | 'ongoing'::text |
| started_at | timestamp with time zone | NO | now() |
| ended_at | timestamp with time zone | YES | none |
| last_location_at | timestamp with time zone | YES | none |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((((status = 'ongoing'::text) AND (ended_at IS NULL) AND (ended_by_user_id IS NULL)) OR ((status = 'completed'::text) AND (ended_at IS NOT NULL) AND (ended_at >= started_at))))`
- `CHECK (((last_location_at IS NULL) OR (last_location_at >= started_at)))`
- `FOREIGN KEY (ended_by_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `UNIQUE (school_id, id, route_id)`
- `UNIQUE (school_id, id, trip_type_snapshot)`
- `FOREIGN KEY (school_id, trip_template_id, bus_id, route_id) REFERENCES trip_templates(school_id, id, bus_id, route_id)`
- `FOREIGN KEY (started_by_user_id) REFERENCES users(id)`
- `CHECK ((status = ANY (ARRAY['ongoing'::text, 'completed'::text])))`
- `CHECK ((length(TRIM(BOTH FROM trip_name_snapshot)) > 0))`
- `CHECK ((trip_type_snapshot = ANY (ARRAY['pickup'::text, 'drop'::text])))`
- Partial index: `CREATE UNIQUE INDEX unique_ongoing_trip_per_bus ON public.trip_sessions USING btree (school_id, bus_id) WHERE (status = 'ongoing'::text)`

## TripRoster — `trip_session_students`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Created on trip start; roster endpoint joins attendance rather than returning raw roster rows.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| trip_session_id | uuid | NO | none |
| route_id | uuid | NO | none |
| student_id | uuid | NO | none |
| assigned_route_stop_id | uuid | NO | none |
| student_snapshot | jsonb | YES | none |
| stop_sequence_snapshot | integer | NO | none |
| created_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, route_id, assigned_route_stop_id) REFERENCES route_stops(school_id, route_id, id)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- `FOREIGN KEY (school_id, trip_session_id, route_id) REFERENCES trip_sessions(school_id, id, route_id)`
- `UNIQUE (school_id, trip_session_id, student_id)`
- `CHECK ((stop_sequence_snapshot > 0))`

## Attendance — `attendance`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff roster/write; linked parent status and SSE. Parent cannot mutate.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| trip_session_id | uuid | NO | none |
| student_id | uuid | NO | none |
| trip_type_snapshot | text | NO | none |
| status | text | NO | 'pending'::text |
| boarded_time | timestamp with time zone | YES | none |
| deboarded_time | timestamp with time zone | YES | none |
| absent_time | timestamp with time zone | YES | none |
| marked_by_user_id | uuid | YES | none |
| recorded_at | timestamp with time zone | YES | none |
| server_received_at | timestamp with time zone | YES | none |
| version | integer | NO | 0 |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((status = ANY (ARRAY['pending'::text, 'absent'::text])) OR ((status = 'boarded'::text) AND (trip_type_snapshot = 'pickup'::text)) OR ((status = 'deboarded'::text) AND (trip_type_snapshot = 'drop'::text))))`
- `CHECK ((((status = 'pending'::text) AND (boarded_time IS NULL) AND (deboarded_time IS NULL) AND (absent_time IS NULL)) OR ((status = 'boarded'::text) AND (boarded_time IS NOT NULL) AND (deboarded_time IS NULL) AND (absent_time IS NULL)) OR ((status = 'deboarded'::text) AND (deboarded_time IS NOT NULL) AND (boarded_time IS NULL) AND (absent_time IS NULL)) OR ((status = 'absent'::text) AND (absent_time IS NOT NULL) AND (boarded_time IS NULL) AND (deboarded_time IS NULL))))`
- `CHECK ((((status = 'pending'::text) AND (version = 0) AND (marked_by_user_id IS NULL) AND (recorded_at IS NULL) AND (server_received_at IS NULL)) OR ((status <> 'pending'::text) AND (version > 0) AND (marked_by_user_id IS NOT NULL) AND (recorded_at IS NOT NULL) AND (server_received_at IS NOT NULL)) OR ((status = 'pending'::text) AND (version > 0) AND (recorded_at IS NOT NULL) AND (server_received_at IS NOT NULL))))`
- `FOREIGN KEY (marked_by_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `TRIGGER DEFERRABLE INITIALLY DEFERRED`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `UNIQUE (school_id, id, trip_session_id, student_id)`
- `FOREIGN KEY (school_id, trip_session_id, student_id) REFERENCES trip_session_students(school_id, trip_session_id, student_id)`
- `UNIQUE (school_id, trip_session_id, student_id)`
- `FOREIGN KEY (school_id, trip_session_id, trip_type_snapshot) REFERENCES trip_sessions(school_id, id, trip_type_snapshot)`
- `CHECK ((status = ANY (ARRAY['pending'::text, 'boarded'::text, 'deboarded'::text, 'absent'::text])))`
- `CHECK ((trip_type_snapshot = ANY (ARRAY['pickup'::text, 'drop'::text])))`
- `CHECK ((version >= 0))`

## AttendanceEvent — `attendance_events`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff POST/GET events and sync. Conductor read scope differs from write scope. client_event_id identifies committed actions including undo. previous_version and resulting_version define order. See [sync outcomes](offline-sync-contract.md).

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| attendance_id | uuid | NO | none |
| trip_session_id | uuid | NO | none |
| student_id | uuid | NO | none |
| performed_by_user_id | uuid | NO | none |
| client_event_id | uuid | NO | none |
| action_type | text | NO | none |
| previous_status | text | NO | none |
| new_status | text | NO | none |
| previous_version | integer | NO | none |
| resulting_version | integer | NO | none |
| undo_of_event_id | uuid | YES | none |
| device_recorded_at | timestamp with time zone | NO | none |
| server_received_at | timestamp with time zone | NO | now() |
| created_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `TRIGGER DEFERRABLE INITIALLY DEFERRED`
- `CHECK ((action_type = ANY (ARRAY['mark_boarded'::text, 'mark_deboarded'::text, 'mark_absent'::text, 'undo'::text])))`
- `CHECK ((resulting_version = (previous_version + 1)))`
- `CHECK (((action_type = 'undo'::text) = (undo_of_event_id IS NOT NULL)))`
- `CHECK ((((action_type = 'mark_boarded'::text) AND (new_status = 'boarded'::text)) OR ((action_type = 'mark_deboarded'::text) AND (new_status = 'deboarded'::text)) OR ((action_type = 'mark_absent'::text) AND (new_status = 'absent'::text)) OR ((action_type = 'undo'::text) AND (new_status = 'pending'::text))))`
- `CHECK ((new_status = ANY (ARRAY['pending'::text, 'boarded'::text, 'deboarded'::text, 'absent'::text])))`
- `FOREIGN KEY (performed_by_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `CHECK ((previous_status = ANY (ARRAY['pending'::text, 'boarded'::text, 'deboarded'::text, 'absent'::text])))`
- `CHECK ((previous_version >= 0))`
- `UNIQUE (school_id, attendance_id, resulting_version)`
- `FOREIGN KEY (school_id, attendance_id, trip_session_id, student_id) REFERENCES attendance(school_id, id, trip_session_id, student_id)`
- `UNIQUE (school_id, client_event_id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id)`
- `FOREIGN KEY (school_id, undo_of_event_id) REFERENCES attendance_events(school_id, id)`
- Partial index: `CREATE UNIQUE INDEX attendance_events_undo_once ON public.attendance_events USING btree (school_id, undo_of_event_id) WHERE (undo_of_event_id IS NOT NULL)`

## GpsLocation — `bus_location_history`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff location/sync ingestion only. No history GET. The durable location row confirms retries at six decimal places for coordinates and two for telemetry. Late in-trip samples can remain history only.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | bigint | NO | identity |
| school_id | uuid | NO | none |
| bus_id | uuid | NO | none |
| trip_session_id | uuid | YES | none |
| client_location_id | uuid | NO | none |
| latitude | numeric | NO | none |
| longitude | numeric | NO | none |
| speed_kmh | numeric | YES | none |
| heading | numeric | YES | none |
| accuracy_meters | numeric | YES | none |
| device_recorded_at | timestamp with time zone | NO | none |
| server_received_at | timestamp with time zone | NO | now() |
| created_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((accuracy_meters >= (0)::numeric))`
- `CHECK (((heading >= (0)::numeric) AND (heading < (360)::numeric)))`
- `CHECK (((latitude >= ('-90'::integer)::numeric) AND (latitude <= (90)::numeric)))`
- `CHECK (((longitude >= ('-180'::integer)::numeric) AND (longitude <= (180)::numeric)))`
- `PRIMARY KEY (id)`
- `UNIQUE (school_id, bus_id, client_location_id)`
- `FOREIGN KEY (school_id, bus_id) REFERENCES buses(school_id, id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (school_id, trip_session_id, bus_id) REFERENCES trip_sessions(school_id, id, bus_id)`
- `CHECK ((speed_kmh >= (0)::numeric))`
- Partial index: `CREATE INDEX bus_location_history_trip_time_idx ON public.bus_location_history USING btree (school_id, trip_session_id, device_recorded_at DESC) WHERE (trip_session_id IS NOT NULL)`

## BusLiveState — `bus_live_state`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff fleet/live and location acknowledgment; parent SSE limited projection.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| school_id | uuid | NO | none |
| bus_id | uuid | NO | none |
| active_trip_session_id | uuid | YES | none |
| latitude | numeric | YES | none |
| longitude | numeric | YES | none |
| speed_kmh | numeric | YES | none |
| heading | numeric | YES | none |
| accuracy_meters | numeric | YES | none |
| last_location_at | timestamp with time zone | YES | none |
| last_heartbeat_at | timestamp with time zone | YES | none |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((accuracy_meters >= (0)::numeric))`
- `CHECK (((latitude IS NULL) = (longitude IS NULL)))`
- `CHECK (((last_location_at IS NULL) OR (latitude IS NOT NULL)))`
- `CHECK (((heading >= (0)::numeric) AND (heading < (360)::numeric)))`
- `CHECK (((latitude >= ('-90'::integer)::numeric) AND (latitude <= (90)::numeric)))`
- `CHECK (((longitude >= ('-180'::integer)::numeric) AND (longitude <= (180)::numeric)))`
- `PRIMARY KEY (school_id, bus_id)`
- `FOREIGN KEY (school_id, active_trip_session_id, bus_id) REFERENCES trip_sessions(school_id, id, bus_id)`
- `FOREIGN KEY (school_id, bus_id) REFERENCES buses(school_id, id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `CHECK ((speed_kmh >= (0)::numeric))`
- Partial index: `CREATE INDEX bus_live_state_active_trip_idx ON public.bus_live_state USING btree (school_id, active_trip_session_id) WHERE (active_trip_session_id IS NOT NULL)`

## StopProgress — `trip_stop_progress`

Ownership: school_id tenant-owned under RLS.

Staff see scoped progress and parents see their relevant stop.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| trip_session_id | uuid | NO | none |
| route_stop_id | uuid | NO | none |
| route_id | uuid | NO | none |
| stop_sequence | integer | NO | none |
| status | text | NO | 'upcoming'::text |
| arrived_at | timestamp with time zone | YES | none |
| departed_at | timestamp with time zone | YES | none |
| eta_source_at | timestamp with time zone | YES | none |
| eta_evaluated_at | timestamp with time zone | YES | none |
| segment_seconds | integer | YES | none |
| eta_quality | text | YES | none |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((departed_at IS NULL) OR ((arrived_at IS NOT NULL) AND (departed_at >= arrived_at))))`
- `CHECK (((status <> 'upcoming'::text) OR ((arrived_at IS NULL) AND (departed_at IS NULL))))`
- `CHECK (((status <> 'arrived'::text) OR ((arrived_at IS NOT NULL) AND (departed_at IS NULL))))`
- `CHECK (((status <> 'passed'::text) OR (departed_at IS NOT NULL)))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (school_id, route_stop_id, route_id) REFERENCES route_stops(school_id, id, route_id)`
- `FOREIGN KEY (school_id, trip_session_id, route_id) REFERENCES trip_sessions(school_id, id, route_id)`
- `UNIQUE (school_id, trip_session_id, route_stop_id)`
- `UNIQUE (school_id, trip_session_id, stop_sequence)`
- `CHECK ((status = ANY (ARRAY['upcoming'::text, 'arrived'::text, 'passed'::text])))`
- `CHECK ((stop_sequence > 0))`

## Eta — `trip_stop_eta`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Staff trip ETA; parent status/SSE estimated_arrival_at projection.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| trip_session_id | uuid | NO | none |
| route_stop_id | uuid | NO | none |
| route_id | uuid | NO | none |
| estimated_arrival_at | timestamp with time zone | NO | none |
| remaining_seconds | integer | NO | none |
| calculated_at | timestamp with time zone | NO | none |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `PRIMARY KEY (id)`
- `CHECK ((remaining_seconds >= 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (school_id, route_stop_id, route_id) REFERENCES route_stops(school_id, id, route_id)`
- `FOREIGN KEY (school_id, trip_session_id, route_id) REFERENCES trip_sessions(school_id, id, route_id)`
- `UNIQUE (school_id, trip_session_id, route_stop_id)`

## Notification — `notifications`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Recipient-only GET and PATCH read; attendance inserts picked/dropped/absent.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| recipient_user_id | uuid | NO | none |
| student_id | uuid | YES | none |
| bus_id | uuid | YES | none |
| trip_session_id | uuid | YES | none |
| notification_type | text | NO | none |
| title | text | NO | none |
| message | text | NO | none |
| deduplication_key | text | NO | none |
| created_at | timestamp with time zone | NO | now() |
| read_at | timestamp with time zone | YES | none |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK (((read_at IS NULL) OR (read_at >= created_at)))`
- `CHECK ((length(TRIM(BOTH FROM deduplication_key)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM message)) > 0))`
- `CHECK ((notification_type = ANY (ARRAY['bus_started'::text, 'bus_near_stop'::text, 'picked'::text, 'dropped'::text, 'absent'::text, 'bus_inactive'::text])))`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (recipient_user_id) REFERENCES users(id)`
- `FOREIGN KEY (school_id, bus_id) REFERENCES buses(school_id, id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, id, recipient_user_id)`
- `UNIQUE (school_id, recipient_user_id, deduplication_key)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- `FOREIGN KEY (school_id, trip_session_id) REFERENCES trip_sessions(school_id, id)`
- `CHECK ((length(TRIM(BOTH FROM title)) > 0))`
- Partial index: `CREATE INDEX notifications_unread_idx ON public.notifications USING btree (school_id, recipient_user_id, created_at DESC) WHERE (read_at IS NULL)`

## NotificationPreference — `notification_preferences`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /me/snapshot returns own rows; PATCH /me/children/{id}/notification-preferences writes for an active verified child.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| parent_user_id | uuid | NO | none |
| student_id | uuid | NO | none |
| bus_started_enabled | boolean | NO | true |
| bus_near_stop_enabled | boolean | NO | true |
| picked_enabled | boolean | NO | true |
| dropped_enabled | boolean | NO | true |
| absent_enabled | boolean | NO | true |
| near_stop_minutes | integer | NO | 5 |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((near_stop_minutes > 0))`
- `FOREIGN KEY (parent_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (school_id, parent_user_id, student_id) REFERENCES parent_student_links(school_id, parent_user_id, student_id)`
- `UNIQUE (school_id, parent_user_id, student_id)`

## ParentStopSelection — `parent_stop_selections`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: GET /me/snapshot returns own rows; PUT /me/children/{id}/stop upserts for an active verified child. Migration 011 trigger checks the active assignment and stop membership in its route.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| parent_user_id | uuid | NO | none |
| student_id | uuid | NO | none |
| trip_template_id | uuid | NO | none |
| route_stop_id | uuid | NO | none |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `FOREIGN KEY (parent_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, parent_user_id, student_id, trip_template_id)`
- `FOREIGN KEY (school_id, parent_user_id, student_id) REFERENCES parent_student_links(school_id, parent_user_id, student_id)`
- `FOREIGN KEY (school_id, route_stop_id) REFERENCES route_stops(school_id, id)`
- `FOREIGN KEY (school_id, trip_template_id) REFERENCES trip_templates(school_id, id)`

## DeviceToken — `device_tokens`

Ownership: global user-owned; app.user_id RLS.

API / authorized roles: Storage implemented; API exposure PLANNED. No authorized public route yet.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| user_id | uuid | NO | none |
| device_id | text | NO | none |
| fcm_token | text | NO | none |
| platform | text | NO | none |
| is_active | boolean | NO | true |
| last_seen_at | timestamp with time zone | YES | none |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((length(TRIM(BOTH FROM device_id)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM fcm_token)) > 0))`
- `UNIQUE (id, user_id)`
- `PRIMARY KEY (id)`
- `CHECK ((platform = ANY (ARRAY['android'::text, 'ios'::text, 'web'::text])))`
- `FOREIGN KEY (user_id) REFERENCES users(id)`
- Partial index: `CREATE UNIQUE INDEX device_tokens_active_device_uq ON public.device_tokens USING btree (user_id, device_id) WHERE is_active`
- Partial index: `CREATE UNIQUE INDEX device_tokens_active_token_uq ON public.device_tokens USING btree (fcm_token) WHERE is_active`

## AuthenticationSession — `auth_sessions`

Ownership: user-owned RLS; nullable school_id added in migration 017; API-created sessions always bind school.

API / authorized roles: Login returns bearer token and expiry; logout revokes own session. Raw session row/hash never exposed.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md).

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| user_id | uuid | NO | none |
| refresh_token_hash | text | NO | none |
| device_id | text | NO | none |
| expires_at | timestamp with time zone | NO | none |
| revoked_at | timestamp with time zone | YES | none |
| created_at | timestamp with time zone | NO | now() |
| last_used_at | timestamp with time zone | YES | none |
| school_id | uuid | YES | none |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((expires_at > created_at))`
- `CHECK (((revoked_at IS NULL) OR (revoked_at >= created_at)))`
- `CHECK (((last_used_at IS NULL) OR (last_used_at >= created_at)))`
- `CHECK ((length(TRIM(BOTH FROM device_id)) > 0))`
- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM refresh_token_hash)) > 0))`
- `UNIQUE (refresh_token_hash)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (user_id) REFERENCES users(id)`
- Partial index: `CREATE INDEX auth_sessions_user_active_idx ON public.auth_sessions USING btree (user_id, expires_at) WHERE (revoked_at IS NULL)`

## AuditRecord — `audit_logs`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Storage implemented; API exposure PLANNED. No authorized public route yet.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | bigint | NO | identity |
| school_id | uuid | NO | none |
| performed_by_user_id | uuid | YES | none |
| action | text | NO | none |
| entity_type | text | NO | none |
| entity_id | uuid | YES | none |
| old_values | jsonb | YES | none |
| new_values | jsonb | YES | none |
| created_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((length(TRIM(BOTH FROM action)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM entity_type)) > 0))`
- `CHECK (((new_values IS NULL) OR (jsonb_typeof(new_values) = 'object'::text)))`
- `CHECK (((old_values IS NULL) OR (jsonb_typeof(old_values) = 'object'::text)))`
- `FOREIGN KEY (performed_by_user_id) REFERENCES users(id)`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`

## NotificationDelivery — `notification_deliveries`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Storage implemented; API exposure PLANNED. No authorized public route yet.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| notification_id | uuid | NO | none |
| recipient_user_id | uuid | NO | none |
| device_token_id | uuid | NO | none |
| status | text | NO | 'pending'::text |
| attempt_count | integer | NO | 0 |
| next_attempt_at | timestamp with time zone | YES | none |
| sent_at | timestamp with time zone | YES | none |
| last_error | text | YES | none |
| created_at | timestamp with time zone | NO | now() |
| updated_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((attempt_count >= 0))`
- `CHECK (((status <> 'sent'::text) OR (sent_at IS NOT NULL)))`
- `FOREIGN KEY (device_token_id, recipient_user_id) REFERENCES device_tokens(id, user_id)`
- `PRIMARY KEY (id)`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `UNIQUE (school_id, notification_id, device_token_id)`
- `FOREIGN KEY (school_id, notification_id, recipient_user_id) REFERENCES notifications(school_id, id, recipient_user_id)`
- `CHECK ((status = ANY (ARRAY['pending'::text, 'sent'::text, 'failed'::text, 'cancelled'::text])))`
- Partial index: `CREATE INDEX notification_deliveries_pending_idx ON public.notification_deliveries USING btree (next_attempt_at, created_at) WHERE (status = ANY (ARRAY['pending'::text, 'failed'::text]))`

## OtpChallenge — `otp_challenges`

Ownership: school_id tenant-owned; app.school_id RLS.

API / authorized roles: Demo challenge request/verify use this table internally. Challenge ID and expiry are exposed on issue. Production OTP is planned.

Client differences: see [conductor](mappings/conductor.md), [parent](mappings/parent.md), [fleet](mappings/fleet-manager.md), [dashboard](mappings/school-dashboard.md). Storage existence must not be mistaken for implemented application functionality.

| Field | PostgreSQL type | Nullable | Default / generated |
|---|---|---|---|
| id | uuid | NO | gen_random_uuid() |
| school_id | uuid | NO | none |
| student_id | uuid | NO | none |
| phone_number | text | NO | none |
| purpose | text | NO | none |
| otp_hash | text | NO | none |
| expires_at | timestamp with time zone | NO | none |
| attempt_count | integer | NO | 0 |
| max_attempts | integer | NO | 5 |
| consumed_at | timestamp with time zone | YES | none |
| created_at | timestamp with time zone | NO | now() |

Keys, relationships and allowed values (actual PostgreSQL constraint definitions):

- `CHECK ((attempt_count >= 0))`
- `CHECK ((attempt_count <= max_attempts))`
- `CHECK ((expires_at > created_at))`
- `CHECK (((consumed_at IS NULL) OR (consumed_at >= created_at)))`
- `CHECK ((max_attempts > 0))`
- `CHECK ((length(TRIM(BOTH FROM otp_hash)) > 0))`
- `CHECK ((length(TRIM(BOTH FROM phone_number)) > 0))`
- `PRIMARY KEY (id)`
- `CHECK ((length(TRIM(BOTH FROM purpose)) > 0))`
- `FOREIGN KEY (school_id) REFERENCES schools(id)`
- `FOREIGN KEY (school_id, student_id) REFERENCES students(school_id, id)`
- Partial index: `CREATE INDEX otp_challenges_expiry_idx ON public.otp_challenges USING btree (expires_at) WHERE (consumed_at IS NULL)`

## Parent, Conductor and FleetManager (role projections)

These are three canonical role models, not separate tables. Identity is users.id; membership identity is school_memberships.id. Parent uses role=parent plus verified active ParentStudentLink; Conductor uses role=conductor and StaffAssignment; FleetManager uses role=fleet_manager. User fields/nullability and membership relationships are defined above. No username, conductor code, fleet zone or role-specific profile column exists. GET /staff provides role-filtered directory access. Conductor detail, profile edits, activation and credential reset are implemented. User/membership identity is server authoritative; never translate a local username, Room Long or display name directly into UUID. See mapping documents for actual local fields and API scope.

## FeatureManagement

Supported school switches are stored in schools.management_features as a JSON object. Missing values mean enabled. The API accepts whitelisted boolean keys and exposes GET/PATCH /school/features to school_admin. Every update is audited. Individual overrides and UI display policies remain planned. See the explicit control map in mappings/school-dashboard.md.


## Step 7 constraint and privilege changes

Migration 022 adds route_stops.is_active and schools.management_features. A partial unique index on school_id, route_id, stop_sequence applies to active route stops. Archived IDs remain available for historical foreign keys. The previous unconditional sequence constraint is replaced.

Migration 023 adds nullable trip_templates.conductor_user_id and a generated conductor_role. A composite foreign key proves conductor membership in the template school.

Migration 024 repairs audit secret-key inspection by applying keyvalue() only to JSON objects, including nested objects. Audit logs remain append-only. The scoped manage_conductor_identity function checks active school-admin membership, conductor membership, and exclusive identity ownership before global profile or credential changes. It revokes the target school's sessions when requested.

There are 29 application tables and 24 applied migrations. Management uses existing tenant RLS and parameterized SQL.

## Step 7.1 update to P04 / G10

School features, category application gates and individual overrides now use the existing schools.management_features JSONB column. The reserved overrides object is keyed by entity type, UUID and permission. Administrative PUT replaces one scoped override set and appends an audit record. GET /me/features resolves the caller's flags. This supersedes earlier statements describing overrides as planned. App-only controls and unresolved presentation behavior are listed in mappings/school-dashboard.md.

Migration 025 captures resource_snapshot on start with bus number, registration, route name, starter name and template conductor identity (otherwise the conductor starter when available). student_snapshot preserves name, admission number, class, section, assignment UUID and stop UUID/name. Legacy nulls mean unknown. Legacy roster display names and admission numbers fall back to current records. Duration in seconds and totals by attendance status are computed on read.

## GPS projections

History stores device_recorded_at and server_received_at separately. bus_live_state.last_location_at holds capture time and last_heartbeat_at holds authorized server contact. connection_status, tracking_active, tracking_available and location_freshness are [derived fields](gps-connectivity-contract.md). Legacy heartbeat values remain unchanged until new contact.

[Server ETA](eta-contract.md) defines migration 026 quality values and read-time availability. Migration 027 validates sequence when setting the snapshot. trip_stop_eta holds the last successful estimate. Progress metadata determines whether it remains current.
