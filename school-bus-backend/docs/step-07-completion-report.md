# STEP 7 — COMPLETED WITH APPROVED EXCEPTION

## Final source verification, 12 December 2026

AC-11 passed review of effective policy resolution, school and application gates, scoped overrides, audit and enforcement. AC-20 retains its historical failure for 23 Parent App differences. The approved 291-file baseline matched. The independent isolated run passed 24/24 with zero skips. Both catalogs matched all 25 checksums including 025_trip_display_snapshots.sql. OpenAPI covered 83 operations and validated 177 examples. Only the two reports changed during regression. Those external edits were preserved. Final checks found no active development process or further changes. Evidence and pre-update report copies are in D:/bus/recovery/final-07-08-20261212-1642.

## Final prerequisite verification, 12 December 2026

AC-11 passes. The original failure predates Step 7.1. The integrated features.js applies school settings and application gates before scoped overrides. Management routes and trip, attendance and GPS writes enforce permissions. The isolated feature regression verified defaults, overrides, isolation, role checks and audit. Client display controls remain as described below. AC-20 retains its historical failure and the approved exception. The current 291-file approved baseline matched throughout the stable run.

Migration 025 belongs to Step 8. Both catalogs matched all 25 local migration checksums with none pending. No migration or main write was required.

The isolated school_bus_tracking_test suite passed 24/24 with no failures, cancellations or skips. OpenAPI matched 83 runtime operations and 177 examples validated. Both databases matched all 25 migrations. Evidence is in D:/bus/recovery/prereq-20261212-164120 including full.txt, openapi.json, snapshot.log, main-*.json and hash inventories. To undo this verification, compare the two reports with copy/docs and reverse only these report edits.

## Approved reconciliation, 12 December 2026

The user approved the current baseline for future development. AC-20 remains a historical FAIL due to the 23 Parent App differences documented below. Closure is approved with 21 PASS, 1 historical FAIL and 0 unverified. This supersedes the earlier approval request.

All 291 captured application files matched Step 7.1 and remained identical through verification. The approved SHA-256 inventory is D:/bus/recovery/step-071-approved-20261212/approved-application-baseline.json.

025_trip_display_snapshots.sql was already applied on main and isolated test. All 25 checksums match on both databases with zero pending. Migration 025 SHA-256 is 7ebc4dac37af3b8524ca42e305d869e3270429ff8e92446224911e5882565fa9. It adds nullable JSONB resource_snapshot on trip_sessions and student_snapshot on trip_session_students. The data dictionary and OpenAPI trip and roster schemas cover these display values. Legacy nulls indicate unknown historical values. Roster names and admission numbers can fall back to current records. Parent snapshots omit resource_snapshot. No database changes were needed.

Isolated affected tests passed 4/4 and full regression passed 24/24 with zero failures or skips. OpenAPI matched 83 runtime operations and validated 177 examples. An external step-08-completion-report.md appeared before full regression. All original backend files retained their hashes. The 81-file backend manifest at full-suite start matched the final manifest before this report update.

Evidence beside the approved inventory includes affected.txt, full.txt, migrations.json, openapi.json, backendintermediate.json, backendfinal.json, appsfinal.json and the previous report.

## Historical record

# STEP 7 — PARTIALLY COMPLETED

## Step 7.1 reconciliation

The original report is retained below. This section supersedes its current-status statements. Feature Management now includes all eight dashboard categories, affected application switches, individual student/conductor/fleet-manager overrides, effective retrieval, school-scoped audit history and operational enforcement. The supported server policy is documented in contracts/business-rules.md. App display, dialing and child selection still require application-side enforcement. The dashboard supplies no server-side child selection rule. The server treats disabled category/application gates as stronger than individual values. This interpretation preserves scope and explicit category shutdown.

The backend has 83 operations, including GET /me/features and GET/PUT /school/features/{type}/{id}. No migration was introduced by Step 7.1. It reuses migration 022 storage and the existing audit mechanism. The original 24-migration baseline is retained as historical evidence. An independent concurrent task added migration 025 and changed the shared backend during this reconciliation. Its migration and lifecycle behavior are outside this certification. No main database changes were made by Step 7.1.

The isolated suite recorded 24 passed, zero failed and zero skipped, including the concurrent lifecycle subtest and the new feature subtest. The latter covers inheritance, overrides, app gates, audit, cross-school isolation, unauthorized settings changes, disabled live access and continued role/assignment enforcement. OpenAPI runtime parity covers 83 operations and 176 examples. A temporary duplicate declaration appeared during an external edit and was resolved before successful validation. Exclusive workspace access could not be established. The suite result describes the tested revision.

### Parent App and recovery evidence

The original 23 differences comprise 19 present files with changed hashes and four absent files. The missing files are the debug manifest, BackendApi.kt, ParentSnapshot.kt and AmoledDarkModeTest.kt. Two of the 23 paths match the local premium ZIP byte-for-byte. The remaining evidence cannot identify the editor or prove a particular restore source. SafeRideRepository now uses sample data and local preferences. Historical adapter assumptions conflict with the current client implementation. No replacement wire protocol was found. The mapping records that distinction.

Step 7.1 compared all 291 captured application files by relative path and SHA-256, including added and missing paths. No differences were found. Generated builds, dependency trees, IDE caches and private/backups directories were excluded. No application source was edited. The original historical failure stands. Approval is requested to adopt the current verified application baseline for future work.

Evidence and recovery directory

D:/bus/recovery/step-071-20261212-162932

Files include appsbefore.json, appsafter.json, backendbefore.json, backendafter.json, parent-origin.json, focused.txt, suite.txt and openapi.json. Original source, docs and tests are retained in that folder. The complete 23-path comparison records old and current hashes and archive matches. For rollback, merge only this task's feature changes out of src/api.js, src/management.js, tests/management.test.js and the contracts using the saved copies. Remove the new features module only after its imports have been removed. Preserve concurrent edits. No database rollback is needed. Existing school flags and overrides should be retained.

### Re-evaluation of all original criteria

| Criterion | Result | Basis |
|---|---|---|
| AC-01 | PASS | Retained original evidence below. |
| AC-02 | PASS | Retained original evidence below. |
| AC-03 | PASS | Retained original evidence below. |
| AC-04 | PASS | Retained original evidence below. |
| AC-05 | PASS | Retained original evidence below. |
| AC-06 | PASS | Retained original evidence below. |
| AC-07 | PASS | Retained original evidence below. |
| AC-08 | PASS | Retained original evidence below. |
| AC-09 | PASS | Retained original evidence below. |
| AC-10 | PASS | Retained original evidence below. |
| AC-11 | PASS | School, application and entity policies implemented and regression tested. |
| AC-12 | PASS | Retained original evidence below. |
| AC-13 | PASS | Retained original evidence below. |
| AC-14 | PASS | Retained original evidence below. |
| AC-15 | PASS | Retained original evidence below. |
| AC-16 | PASS | Retained original evidence below. |
| AC-17 | PASS | Retained original evidence below. |
| AC-18 | PASS | Isolated suite passed, including feature regression. |
| AC-19 | PASS | Retained original evidence below. |
| AC-20 | FAIL | Historical Parent App changes remain recorded. Current hash comparison passed. |
| AC-21 | PASS | 83 runtime operations matched OpenAPI. |
| AC-22 | PASS | Reconciliation, evidence and rollback recorded. |

Totals are 21 passed, 1 failed and 0 unverified. No criteria are inapplicable.

---

## Historical Step 7 report

# STEP 7 â€” PARTIALLY COMPLETED

Recorded 12 December 2026 in Asia/Kolkata.

The backend now exposes 80 HTTP operations, up from 55. Management writes are school-admin authorized and audited. Three forward migrations are applied on main and isolated test databases, bringing the migration count to 24. The database retains 29 application tables.

## Delivered management APIs

- Students support creation, detail retrieval, editing, admission uniqueness, activation, search, filtering and bounded pagination.
- Guardian contacts support creation, detail retrieval, editing and authorization removal. Parent links enforce school membership and student relationships.
- Buses support validated creation, detail retrieval, editing, capacity and safe deactivation.
- Conductors support provisioning with phone, directory/detail reads, profile editing, membership activation, credential reset and school-session revocation.
- Staff assignment writes prevent interval conflicts. Atomic reassignment retains the old row.
- Routes and stops support validated coordinates, detail reads and editing. Route stops support segment durations, archival and transactional reordering.
- Trip templates support pickup/drop, bus, route, optional conductor, student assignments, local departure time, weekdays and activation. Equal departures on overlapping weekdays conflict.
- School settings support existing profile fields and timezone.
- Feature Management supports school-specific switches for named management and operational endpoints. Individual overrides, category appPermissions and read-projection visibility remain incomplete.
- Student import supports preview, row errors, duplicate detection, related guardian/transport validation and atomic batches of 100. Paged exports support students, buses, conductors, attendance and trips.

## Security and history

Step 6 bearer sessions, role checks, school transactions, RLS and relationship foreign keys remain in use. Fleet Manager mutations remain denied. Hashes never enter response payloads or audit values.

School membership deactivation and credential reset revoke school sessions. Global conductor profile changes require exclusive ownership by that school's conductor membership. The security-definer helper validates administrator and target membership before mutation.

Management and trip creation use a school transaction lock. Active trips prevent changes that invalidate their bus, staff, students or template. Existing trip roster and stop-progress snapshots retain their sequence values. Archival retains foreign-key targets. Historical templates require replacement for bus, route or trip-type changes.

## Validation

The complete backend suite ran once after implementation with 22 passed, 0 failed and 0 skipped. It includes the 21 baseline tests and one comprehensive management regression. After the final required-field correction for bus capacity and stop coordinates, the focused management regression passed again.

Coverage includes management creates/reads/edits, validation, duplicates, school isolation, role denial, parent membership validation, staff conflicts and reassignment, route ordering, template conflicts, active-trip restrictions, historical stop preservation, credential/session revocation, school settings, feature denial, import preview/rollback, pagination, export retrieval and audit creation.

OpenAPI 3.0.3 validates using the existing local Swagger parser and AJV installations. Runtime router inspection matches all 80 documented operations. There are 176 validated existing examples. No new dependencies were installed.

## Database recovery and preservation

Verified source recovery directory

D:/bus/recovery/step-07-20261212-142606

The original src, docs, tests and database files were copied before edits and compared by SHA-256.

The ordinary owner backup failed because FORCE RLS prevents a complete owner dump. The existing Step 2 administrative backup wrapper then created and listed a valid archive without changing RLS policies.

D:/bus/school-bus-backend/backups/school_bus_tracking_2026-12-12T09-06-35-323Z.dump

Archive size is 538060 bytes. Its SHA-256 and pg_restore listing are saved locally. This task checked archive readability. A full restore of this new archive was not executed.

Main database changes comprise migrations 022_management.sql, 023_template_conductor.sql and 024_audit_object_keys.sql. Existing rows received default-valued new columns. Before/after row counts and normalized existing-column digests match for all 29 application tables. Migration history and SHA-256 checksums match source files on both databases.

Migration 024 corrects the pre-existing audit JSON trigger, which attempted keyvalue() on scalar descendants and prevented ordinary management audits.

## Application preservation finding

This task wrote only backend code, tests, contracts and recovery evidence. A comparison of 295 application source files found 23 externally changed Parent App files. The other captured application source files match. The changed-file inventory is saved as external-application-changes.csv. External changes were retained. Application preservation cannot be certified, and the initial requirement to ensure no concurrent source modifications was not established successfully.

## Acceptance criteria

| Criterion | Result | Evidence or boundary |
|---|---|---|
| AC-01 | PASS | Recovery copies verified and main archive listed |
| AC-02 | PASS | step-07-checklist.md compared current handlers and mappings |
| AC-03 | PASS | Student management and scoped pagination regression |
| AC-04 | PASS | Guardian contacts and validated parent relationships |
| AC-05 | PASS | Bus fields, uniqueness, capacity and active-trip safeguards |
| AC-06 | PASS | Conductor lifecycle, assignment, reset and revoked sessions |
| AC-07 | PASS | Route/stop management, archival and complete reorder |
| AC-08 | PASS | Nonnegative segment duration field validated |
| AC-09 | PASS | Template relationships and documented equal-departure conflicts |
| AC-10 | PASS | Supported school profile settings |
| AC-11 | FAIL | Supported switches work; complete existing Feature Management policy/override behavior remains open |
| AC-12 | PASS | Student JSON import and paged authorized export support |
| AC-13 | PASS | Management search/filter/pagination contracts |
| AC-14 | PASS | Archived references and historical snapshots preserved |
| AC-15 | PASS | Active-trip management guards and school transaction lock |
| AC-16 | PASS | Baseline security suite and management role/isolation assertions |
| AC-17 | PASS | Three migrations tested and both histories/checksums verified |
| AC-18 | PASS | Full suite 22/0/0; final focused regression 1/0/0 |
| AC-19 | PASS | All 29 main application-table row counts and existing-column digests match |
| AC-20 | FAIL | 23 external Parent App source changes detected |
| AC-21 | PASS | Contracts updated and 80-operation OpenAPI parity validated |
| AC-22 | PASS | This report, evidence and rollback instructions recorded |

Totals are 20 PASS, 2 FAIL, 0 NOT TESTED and 0 NOT APPLICABLE.

## Decisions and limitations

- Use safe archival for referenced entities.
- Keep Fleet Manager master-data mutations denied under established permissions.
- Keep global profile changes restricted when another membership shares the identity.
- Use equal departure time and shared weekdays for schedule conflicts. End times and trip durations have no established scheduling contract.
- Import parsed JSON and leave spreadsheet parsing/formatting in existing frontend workflows.
- Export pages use offsets. Concurrent writes can shift page boundaries.
- Explicitly supported feature switches are enumerated in mappings/school-dashboard.md. Aggregate snapshots and SSE retain Step 6 role scope. Per-entity overrides, category app permissions, parent visibility/calling, notification and ETA display policies require further implementation.
- Schema changes are deployed. No running application process was restarted as part of this task.
- No Step 8 work was performed.

## Changed files

Modified files total 10

- src/api.js
- docs/contracts/openapi.yaml
- docs/contracts/README.md
- docs/contracts/data-dictionary.md
- docs/contracts/business-rules.md
- docs/contracts/permissions.md
- docs/contracts/planned-endpoints.md
- docs/contracts/integration-gap-register.md
- docs/contracts/mappings/school-dashboard.md
- docs/contracts/mappings/fleet-manager.md

Added files total 7

- src/management.js
- tests/management.test.js
- database/migrations/022_management.sql
- database/migrations/023_template_conductor.sql
- database/migrations/024_audit_object_keys.sql
- docs/step-07-checklist.md
- docs/step-07-completion-report.md

## Rollback instructions

First stop backend traffic and preserve any newer work. Compare current files with the recovery copy before restoring only this task's backend edits. Avoid overwriting externally modified application files.

For a complete pre-Step-7 database rollback, restore the verified archive into a new isolated database using the existing administrative backup/restore workflow, validate table contents and privileges, and switch the backend connection after verification. Keep the existing main database for recovery. Restoring the archive over main would discard subsequent records and requires a separate explicit decision.

Do not remove applied migration history or edit applied migration files. A forward corrective migration is preferable if retaining post-Step-7 records. Code-only rollback to the previous router is not fully compatible after route-stop archival or partial sequence uniqueness has been used, so review those records before choosing that approach.

## Local evidence

D:/bus/recovery/step-07-20261212-142606 contains backend-tests.txt, management-final.txt, openapi-validation.json, migrations.json, main-before.json, main-after.json, main-catalog.json, test-catalog.json, database backup logs/checksum, application-source.csv, application-verification.json, external-application-changes.csv, backend-file-changes.json and reproducible validation scripts.

Next planned stage is the trip lifecycle and attendance engine. Step 7's failed acceptance criteria remain recorded for resolution before certification.
