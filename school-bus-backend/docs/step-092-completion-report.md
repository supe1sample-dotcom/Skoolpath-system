# Step 9.2 completed

12 December 2026. All 23 criteria passed. Step 10 remains pending.

## AC-01 to AC-04

[Verified recovery copy](../../../recovery/092-final/copy) and [manifest](../../../recovery/092-final/before.json). The original 659-line api.js now has 60 lines. Largest source changed from api.js (57,425 bytes) to management.js (31,623 bytes). One existing backend implementation file was reorganized into the registrar and 19 new files.

- src/modules contains authentication, snapshot, parents, demo, staff, students, trip-templates, trips, attendance, gps, offline-sync, buses, eta, notifications and realtime. Each folder has a matching .routes.js file.
- src/shared contains authorization.js, validation.js, trip-events.js and errors.js. Database transactions remain in src/config/database.js. Management and feature policies keep their shared registration loops.
- The registrar passes dependencies explicitly. Sync uses the direct write functions. Intermediate import checks caught an unused roster dependency and a missing passwordHash binding. Both were corrected before regression testing.

## AC-05 to AC-15

[Map](../../../documentation/PROJECT-MAP.md) links the 11 guides. They cover 14 feature groups, 83 operations, 29 tables plus tracking, 25 migrations, 49 screen destinations, component and dialog references, configuration names, 25 test cases and 345 maintained files. Client integration notes come from source inspection. See [agent rules](../../../AGENTS.md) and [link validation](../../../recovery/092-final/links.json).

## AC-16 to AC-21

[Evidence](../../../recovery/092-final) includes health.json for loopback startup and both probes, baseline.json and 15 register snapshots for ordered routing and middleware, final.json after shared extraction, and openapi.json for Swagger Parser validation and 177 examples. The Step 9 operation set matched. [Isolated run](../../../recovery/092-final/tests.log) passed 25 with zero failures, cancellations or skips. Coverage includes authentication, RLS, school isolation, lifecycle SSE reads, attendance races, undo and offline replay. Main read-only snapshots main-before.json and main-final.json matched across 29 full-row digests, catalog constraints and 25 applied checksums. Before and after inventories match all 291 protected hashes and 134 directories.

## AC-22 and AC-23

[Status](../../../documentation/DEVELOPMENT-STATUS.md) records completion. To reverse this pass, stop the backend and compare current hashes with after.json. Preserve later edits separately. Restore src/api.js and changed documentation from copy using the same project-relative paths. Archive only the 15 new route files and four shared files listed in after.json and absent from before.json. Preserve backups, clients and database history. Run the Step 9 validator and npm test from the backend before restarting. No database restore is needed.
