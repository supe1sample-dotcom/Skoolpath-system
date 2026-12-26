# STEP 2 — POSTGRESQL AND BACKEND FOUNDATION

STATUS: COMPLETED — Windows service registration and final verification succeeded.

Verified: 12 December 2026, Asia/Calcutta.

## A–B. Outcome and discovered state

Recovered the existing stopped PostgreSQL cluster and standalone Node installation. Main initially had 16 migrations; test had 19. Existing demo data was preserved. No software replacement was needed.

## C. Recovery and backups

Recovery: `D:\bus\recovery\step-02-20261211-154500`; 47 original backend files verified, including protected configuration.

Under `D:\bus\school-bus-backend\backups`:

| Archive | Bytes | Verification |
| --- | ---: | --- |
| school_bus_tracking_step02_20261211-154500.dump | 198756 | Listed; restored; source contents matched |
| school_bus_tracking_test_step02_20261211-154500.dump | 212645 | Listed; restored separately |
| school_bus_tracking_2026-12-11T15-37-46-234Z.dump | 193441 | Existing backup utility; archive listed |

## D–E. Software and PostgreSQL

| Software | Previous | Current | Location under SchoolBusTools |
| --- | --- | --- | --- |
| PostgreSQL | Stopped 17.12 | Running 17.12 | PostgreSQL-17\pgsql\bin |
| Node | Standalone, inaccessible | 24.22.3 on user PATH | node-v24.22.3-win-x64 |
| npm | Inaccessible | 11.19.1 | Same Node directory |

SchoolBusTools: `C:\Users\HP\AppData\Local\SchoolBusTools`.
Data: `pgdata` beneath it. Service `SkoolPathPostgreSQL17`: Running, Auto, NT AUTHORITY\LocalService. Listener: 127.0.0.1:5432; SCRAM-SHA-256. Buffers/work/maintenance: 128/2/32 MB; max_connections=20. Durability remains enabled.

## F. Databases

All owners: school_bus_owner; each has 29 application tables.

| Database | Purpose | Migrations |
| --- | --- | ---: |
| school_bus_tracking | Main, verified | 19 |
| school_bus_tracking_test | Synthetic testing, verified | 19 |
| school_bus_restore_main_step02_20261211 | Retained verified restore | 16 |
| school_bus_restore_test_step02_20261211 | Retained verified restore | 19 |

## G. Migrations

All checksums match; no failures or edits to existing SQL.

| File/version | Main | Test |
| --- | --- | --- |
| 001_foundations.sql | Verified existing | Verified existing |
| 002_students_and_guardians.sql | Verified existing | Verified existing |
| 003_buses_and_staff.sql | Verified existing | Verified existing |
| 004_routes_and_stops.sql | Verified existing | Verified existing |
| 005_templates_and_assignments.sql | Verified existing | Verified existing |
| 006_trip_sessions_and_rosters.sql | Verified existing | Verified existing |
| 007_attendance.sql | Verified existing | Verified existing |
| 008_attendance_events.sql | Verified existing | Verified existing |
| 009_gps_and_live_state.sql | Verified existing | Verified existing |
| 010_trip_progress_and_eta.sql | Verified existing | Verified existing |
| 011_parent_stop_selections.sql | Verified existing | Verified existing |
| 012_notifications.sql | Verified existing | Verified existing |
| 013_authentication.sql | Verified existing | Verified existing |
| 014_audit_logs.sql | Verified existing | Verified existing |
| 015_indexes_and_constraints.sql | Verified existing | Verified existing |
| 016_row_level_security.sql | Verified existing | Verified existing |
| 017_api_access.sql | Applied; repeat verified | Verified existing |
| 018_session_lookup.sql | Applied; repeat verified | Verified existing |
| 019_owner_test_policy.sql | Applied; repeat verified | Verified existing |
## H–J. Security, backend and API

Owner handles migrations; restricted school_bus_app handles runtime. Neither has superuser, CREATEDB, CREATEROLE or BYPASSRLS. Twenty-seven tables enable RLS; 26 force it. Session lookup has restricted execution. Behavioral school isolation, pooling, composite keys, concurrency, attendance and undo passed.

Backend: `D:\bus\school-bus-backend`; `npm.cmd start`; pool=5; http://127.0.0.1:3000.

Health: 200 `{"status":"ok","server":"running"}`.
Database health: 200 `{"status":"ok","database":"connected"}`.
Missing/invalid token: 401 UNAUTHORIZED. Invalid login/wrong school: 401 INVALID_CREDENTIALS. Synthetic login/profile: 200 with matching identity/school; token redacted. Cross-school roster: 200 `[]`. Repeated undo: 409 CONFLICT. Full redacted responses: `D:\bus\setup\step-02\api-smoke-results.json`.

## K. Tests

Target explicitly guarded: school_bus_tracking_test.

| Command | Passed | Failed | Skipped | Exit |
| --- | ---: | ---: | ---: | ---: |
| npm.cmd test, original | 11 | 0 | 0 | 0 |
| npm.cmd test, expanded/final | 17 | 0 | 0 | 0 |
| node D:\bus\setup\step-02\api-smoke.mjs | All assertions | 0 | 0 | 0 |

Post-service rerun: 17 passed, 0 failed, 0 skipped; see D:\bus\setup\step-02\service-tests.log. ℹ duration_ms 9619.1287

## L–N. Changes

Created: `tests\foundation-security.test.js`, `docs\local-development-setup.md`, this report; protected recovery/backups; verification scripts, logs and inventories under `D:\bus\setup\step-02`.

Modified: backend `.env` (HOST, pool, dump path); `database\scripts\run-tests.js` (serial sorted execution); PostgreSQL `pgdata\postgresql.conf`; user PATH; credential/backup ACLs; LocalService access to PostgreSQL binaries/data and service registration. Lockfile/dependencies unchanged.

Database changes: main migrations 017–019; two restore databases; synthetic test records. No main application-row changes, role changes or authentication weakening.

## O–P. Preservation and resources

Bus, Parent, Fleet Manager and School Dashboard: unchanged; 287 hashes match. Approximately 4026 MiB RAM total, 571 MiB available at final check. No unrelated process terminated.

## Q. Acceptance criteria

| Criterion | Status | Evidence |
| --- | --- | --- |
| AC-01 | PASS | Recovery: 47 files hash-verified |
| AC-02 | PASS | Existing cluster discovered |
| AC-03 | PASS | PostgreSQL operational |
| AC-04 | PASS | Server reports 17.12 |
| AC-05 | PASS | Loopback-only listener |
| AC-06 | PASS | SCRAM authentication |
| AC-07 | PASS | Standalone Node 24.22.3 |
| AC-08 | PASS | Normal-shell npm 11.19.1 |
| AC-09 | PASS | Dependencies load; npm ls passes |
| AC-10 | PASS | Main table contents preserved |
| AC-11 | PASS | Two archives restored separately |
| AC-12 | PASS | Existing isolated test DB preserved/backed up |
| AC-13 | PASS | Migration checksums match |
| AC-14 | PASS | All 19 test migrations verified |
| AC-15 | PASS | 29 application tables verified |
| AC-16 | PASS | App is not superuser |
| AC-17 | PASS | No BYPASSRLS or owner membership |
| AC-18 | PASS | Cross-school behavioral checks pass |
| AC-19 | PASS | Concurrent active-trip protection passes |
| AC-20 | PASS | Attendance and undo checks pass |
| AC-21 | PASS | Existing test suites executed |
| AC-22 | PASS | 17 pass; zero skips |
| AC-23 | PASS | Main database operational |
| AC-24 | PASS | 19 main migrations verified |
| AC-25 | PASS | App-role database check passes |
| AC-26 | PASS | Existing server starts |
| AC-27 | PASS | Health HTTP 200 |
| AC-28 | PASS | Database health HTTP 200; SELECT 1 |
| AC-29 | PASS | Synthetic authentication/authorization pass |
| AC-30 | PASS | Controlled restart succeeds |
| AC-31 | PASS | No public exposure configured |
| AC-32 | PASS | 287 application files unchanged |
| AC-33 | PASS | Setup guide and recovery documented |
| AC-34 | PASS | Report contains no credentials |
## R–S. Remaining issue and decisions

No Step 2 blockers remain. Administrator registration succeeded using process-scoped RemoteSigned; service account, automatic startup configuration and loopback listener were verified. Actual reboot was not performed. No global policy change. Existing tools reused; tests serialized for shared fixtures and memory; administrative backup wrapper preserves FORCE RLS. APP_TIMEZONE is not consumed by JavaScript. Existing scrypt and broader authorization/SSE review items remain outside this foundation certification.

## T. Recovery

Follow the exact safe commands in local-development-setup.md. Restore source/config from recovery only after stopping this backend. Restore database archives into a new database; never overwrite main. Original data/configuration and verified restore databases remain available.

## U–V. Final state and next step

PostgreSQL service and backend are running on loopback. Database service startup is Automatic; backend automatic startup remains intentionally unconfigured. Next step: plan and verify controlled local-Wi-Fi backend access. Step 3 has not begun.