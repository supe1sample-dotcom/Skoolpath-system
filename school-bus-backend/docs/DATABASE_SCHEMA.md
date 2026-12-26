# Database schema

The master prompt specifies 29 application tables in a single PostgreSQL database. The repository currently has SQL definitions for the first three in `database/migrations/001_foundations.sql`. The remaining names below are requirements from the prompt, not implemented table definitions.

## Defined in the current migration

| Table | Purpose | Current relationships |
| --- | --- | --- |
| `schools` | School identity, location, timezone, status | Referenced by `school_memberships` |
| `users` | Shared user identity and optional credential hash | Referenced by `school_memberships` |
| `school_memberships` | User role within a school | `school_id` → `schools.id`, `user_id` → `users.id` |

`school_memberships` has a unique constraint on `(school_id, user_id, role)` and allows `school_admin`, `fleet_manager`, `conductor`, or `parent`. Its row-level security policy compares `school_id` with transaction setting `app.school_id` for reads and writes. `schoolTransaction()` sets that value locally for a transaction. The migration does not define school-level policies on `schools` or `users`. Its role grant and policy explicitly name `school_bus_app`.

## Required by the master prompt, pending SQL definitions

| Area | Tables |
| --- | --- |
| Students and guardians | `students`, `parent_student_links`, `student_guardian_contacts` |
| Buses and routes | `buses`, `bus_staff_assignments`, `routes`, `stops`, `route_stops` |
| Trip planning and execution | `trip_templates`, `student_trip_assignments`, `trip_sessions`, `trip_session_students` |
| Attendance | `attendance`, `attendance_events` |
| Location and arrivals | `bus_location_history`, `bus_live_state`, `trip_stop_progress`, `trip_stop_eta`, `parent_stop_selections` |
| Notifications | `notification_preferences`, `device_tokens`, `notifications`, `notification_deliveries` |
| Authentication and audit | `otp_challenges`, `auth_sessions`, `audit_logs` |

These groups contain 26 tables. Their exact columns, foreign keys, indexes, checks, and security policies need migrations before they can be treated as database features. The prompt calls for school-level isolation and fictional data, which require explicit tests once the schema is implemented.
