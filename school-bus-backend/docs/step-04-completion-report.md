# STEP 4 — COMPLETED

Reconciled 12 documentation files on 12 December 2026, Asia/Kolkata. Step 5 was not started.

## Evidence

| Check | Current result |
|---|---|
| Source baseline | 341 protected SHA-256 hashes matched, with no additions or removals during Step 4.1. No parallel writer was observed; preservation is based on before/after manifests. Compared with the original Step 4 baseline, 17 files had changed and 12 had been added before reconciliation. Exact paths are in the comparison evidence. |
| HTTP coverage | 55/55 explicit method/path operations, including 2 health, 52 JSON API and 1 SSE. Six additions relative to the original OpenAPI: demo parent challenge and verify, actor snapshot, parent stop and preference writes, and demo reset. |
| OpenAPI | 3.0.3 validated by Swagger Parser; zero unresolved references or duplicate operation IDs; 392 examples validated with Ajv. |
| Dictionary | 33 canonical model sections: 29 application tables, three role projections and one planned FeatureManagement model. Checked 296 application columns, table names and constraints. Main and test catalog columns, constraints, indexes and policies match. |
| Migrations | 21 source files and 21 applied entries in each of main and isolated test. File names and SHA-256 checksums matched both histories; no pending migrations. Read-only captures matched before and after validation. |
| Backend tests | Existing suite ran once against school_bus_tracking_test: 20 passed, 0 failed, 0 skipped. Included demo authentication and reset isolation. No migrations were run. |
| Live response schemas | 35 representative responses passed against the isolated backend, including snapshots for all four roles and initial empty parent/staff SSE state. The separate schema check did not cover nonempty SSE or live parent stop/preference writes. Temporary test sessions were removed. |
| Main database | Only metadata and migration history were read. No main schema or data writes were performed. Main application rows were not independently digested. |
| Application mappings | Reviewed changed adapters and callers in all four apps. Conductor and parent use cached actor snapshots and refresh loops. Fleet has a backend adapter while current management flows remain local. Dashboard backend-mode snapshot mapping coexists with local features. App builds and device/UI flows were outside this contract validation. |

Evidence directory: `D:\bus\setup\step-04-1`. Key files: `before-hashes.json`, `final-hashes.json`, `hash-comparison.json`, `migrations.json`, `main-catalog.json`, `test-catalog.json`, `after-db/`, `validation.json`, `representative-responses.json`, and `tests.log`. The original Step 4 evidence remains at `D:\bus\setup\step-04`.

Recovery: `recovery.json` records the timestamped backup and its manifest. It contains only the 12 existing documents updated here: OpenAPI, data dictionary, business rules, realtime contract, planned endpoints, gap register, four application mappings, the contract README and this report. Restore those documents individually if needed; external source changes were preserved.

## Acceptance criteria

| AC | Result | Verified scope |
|---|---|---|
| 01 Recovery | PASS | Existing documentation backed up and paths recorded. |
| 02 Dictionary | PASS | Current migration source and both database catalogs reconciled. |
| 03 Existing API coverage | PASS | 55 implemented method/path pairs documented. |
| 04 OpenAPI validation | PASS | Parser, references, operation IDs and examples passed. |
| 05 Identity/isolation | PASS | Tenant context and changed role/object scope documented; isolated authorization tests passed. Known object-scope gaps remain open. |
| 06 Trip/attendance mappings | PASS | Checked affected mappings for template/session UUIDs, status projection and attendance events. |
| 07 Time/numeric standards | PASS | Local template time and weekday array documented alongside UTC and PostgreSQL numeric serialization. |
| 08 Offline synchronization | PASS | Backend per-item responses and current conductor acknowledgment semantics documented, with conflict handling open. |
| 09 GPS/ETA | PASS | Live/GPS and ETA behavior documented, including snapshot availability and outstanding progress/freshness gaps. |
| 10 Auth/errors | PASS | Staff password login, demo challenge/session behavior and error statuses reconciled; production OTP remains planned. |
| 11 SSE | PASS | Current payload fields and reconnect/expiry limitations checked against source; live empty-state shape passed for staff and parent. |
| 12 Four mappings | PASS | All four mappings have current-source traceability and identify local functionality. |
| 13 Missing endpoints/gaps | PASS | Resolved portions reclassified, with remaining scope and delivery gaps retained. |
| 14 Implemented vs planned | PASS | Demo operations and implemented parent storage access are distinguished from production verification, preference enforcement and push. |
| 15 Backend tests | PASS | 20 passed, 0 failed, 0 skipped on the current baseline. |
| 16 Applications unchanged | PASS | Current task's protected source manifests match. |
| 17 Schema/main data unchanged | PASS | Main access was read-only and captures match. Test execution and temporary sessions were isolated. |
| 18 Contract index | PASS | README reflects 55 operations and links all references and mappings. |

Totals: 18 passed, 0 failed, 0 unverified. These are contract acceptance results. Live check limits and open integration gaps are recorded above and in the gap register.
