# Step 8 — Completed

## Final source verification, 12 December 2026

AC-01 through AC-27 remain verified. Source, tests and migrations matched the original Step 8 suite manifest. The backup hash and all 29 normalized main table digests matched. The independent isolated run passed 24/24 with zero skips. Both catalogs matched all 25 checksums including 025_trip_display_snapshots.sql. OpenAPI covered 83 operations and validated 177 examples. Only the two reports changed during regression. Those external edits were preserved. Final checks found no active development process or further changes. Evidence and pre-update report copies are in D:/bus/recovery/final-07-08-20261212-1642.

## Final prerequisite verification, 12 December 2026

The existing implementation and AC-01 through AC-27 evidence below were reviewed against the original request. All 27 pass on the integrated revision. The earlier overlap remains historical. The Step 7 approval report finished updating during initial observation. After that update two identical inventories established the recovery baseline, with 76 verified backend copies. No further external changes were observed through regression. Step 7 closed with the approved AC-20 exception. No runtime changes were needed.

Review covered scoped trip locking and recovery, roster snapshots, attendance version checks, latest-action undo, transactional history and completion. The lifecycle regression exercised races, rollback, parent and staff projections, sibling isolation and history. The 29 main table digests matched the Step 8 post-migration inventory using its normalization. No main writes were issued. All 291 approved application files matched.



The isolated school_bus_tracking_test suite passed 24/24 with no failures, cancellations or skips. OpenAPI matched 83 runtime operations and 177 examples validated. Both databases matched all 25 migrations. Evidence is in D:/bus/recovery/prereq-20261212-164120 including full.txt, openapi.json, snapshot.log, main-*.json and hash inventories. To undo this verification, compare the two reports with copy/docs and reverse only these report edits.

## Original execution record

12 December 2026, Asia/Kolkata

All 27 functional and evidence checks below passed on the final tested revision. The preparation requirement for exclusive access failed. Step 7 was already partial when work started. Its report recorded 23 earlier external Parent App differences and incomplete feature controls. A concurrent Step 7.1 reconciliation updated shared backend files during Step 8. Its report still lists the original baseline issue. Neither that history nor earlier client changes were reversed. The original count was 22 tests. Step 7.1 added one feature subtest and its reported 24 already included the Step 8 subtest. Do not add that count twice.

## Recovery and verification

Evidence directory D:/bus/recovery/step-08-20261212-162852 contains the initial src, tests, docs and migrations copies. All 63 hashes match an independently recorded pre-edit inventory (recovery-check.json). concurrent-src, integrated and pre-contracts preserve intermediate shared revisions. They are comparison material only. A duplicate timestamp declaration during integration was fixed before the successful focused and complete runs. Source, migrations and tests matched the full-suite launch manifest at final verification. The final check compared 291 application files across all four projects by path and SHA-256 with no changes. Dependency, VCS, build, dist and Gradle directories were excluded.

## Changes and behavior

Step 8 touched 15 files including this report. Source changes are in src/api.js and src/management.js (reuse of ISO validator). Tests use tests/management.test.js and tests/lifecycle.js. The migration is database/migrations/025_trip_display_snapshots.sql. Contracts cover openapi.yaml, business-rules.md, data-dictionary.md, integration-gap-register.md, realtime-contract.md and the four application mappings. Feature controls and the additional policy endpoints belong to Step 7.1.

- The existing school lock, tenant transaction, active assignment, optional template conductor and active bus/route checks remain. The unique partial index is unchanged. Start returns a roster. Matching authorized retries retain the existing HTTP 409 contract and return active_trip with current versions. A conflicting starter or template gets no session data. New starts after completion remain possible. Calendar enforcement has no existing rule.
- New snapshots retain student identity and class, assignment and stop, bus labels, route, starter and conductor. Legacy null values cannot reconstruct earlier display data. Old roster labels use current student values when no snapshot exists. Main had zero trip sessions before migration. The parent snapshot omits the staff resource snapshot.
- GET /trips supports ongoing/completed status, bus, starter, template and inclusive/exclusive start time filters. Trip and event reads support stable bounded pages. Restore from ongoing sessions plus roster. End uses the same row lock as attendance. Summary includes elapsed seconds and authorized totals. The existing trigger clears the live reference. Pending remains pending. Last GPS and ETA history remain intact.
- Pickup allows boarding, drop allows deboarding, both allow absence from pending. Version checks and latest-action undo are serialized. The event, current row and notifications commit together. Retry compares actor, trip, student, action, expected version, device instant and resolved undo target. The acknowledgment returns the original event and current attendance. Undo retains all history. Distinct stale actions cannot edit completed trips.
- Parent status and SSE agree on latest start per child with UUID tie-break. Completed sessions disappear from SSE. Staff state includes permitted totals. Polling can miss intermediate changes. Reconcile using REST. There is no push delivery or replay change.
- Step 9 should acknowledge exact committed retries, preserve unsent events, compare server versions and route late new actions for explicit authorized review. Device timestamps alone confer no editing authority. No historical correction workflow or offline engine was added.

## Acceptance evidence

| Criteria | Result and evidence |
|---|---|
| AC-01 | Pass. Verified initial copies and archive listing, recovery-check.json and backup-hash.csv. Exclusive access is a separate failed preparation condition. |
| AC-02 through AC-05 | Pass. Authorized concurrent HTTP starts returned one success and one recoverable conflict. Independent database race tests confirmed unique active bus enforcement. Active lookup and roster recovery included current versions. |
| AC-06 | Pass. Student and bus rename checks retained values. Route reorder retained progress sequence. Existing roster foreign keys and session snapshots remain. |
| AC-07 through AC-12 | Pass. Pickup, drop, absence, wrong direction, non-roster, stale marks, conflicting IDs, retry, undo target mismatch, duplicate undo, later correction and original event retrieval passed. |
| AC-13 through AC-17 | Pass. End raced against a mark. Summary matched the winning order. Repeated end preserved time. Live reference cleared. Historical labels, date/resource filters, pagination and Fleet reads passed. |
| AC-18 through AC-20 | Pass. Synthetic linked siblings, independent statuses, undo, later drop, old retry, authorized parent and staff SSE snapshots and completion removal passed. Initial SSE snapshots were read over HTTP. Continuous reconnect behavior was outside this check. |
| AC-21 and AC-22 | Pass. Parent and cross-school denials, RLS, assignment and feature checks passed. A synthetic exception during event insertion left version zero and no events. |
| AC-23 | Pass. Isolated school_bus_tracking_test full runner executed once by Step 8. 24 passed, 0 failed, 0 skipped, 0 cancelled. See backend-tests.txt, focus2.txt and suite-source.csv. |
| AC-24 and AC-25 | Pass. All 29 application table counts and normalized data digests matched before and after, excluding only newly added columns. All four application source trees matched the Step 8 baseline. See main-before.json, main-after.json and final-check.json. |
| AC-26 | Pass. Swagger Parser, AJV and Express route comparison verified 83 operations and 177 examples. See validation.json and validate-openapi.mjs. |
| AC-27 | Pass. This report and the following rollback procedure are saved locally. |

## Database and rollback

Migration 025 adds two nullable JSONB columns without backfill or policy changes. Test migration and critical tests preceded main deployment. The existing administrative wrapper created and listed backups/school_bus_tracking_2026-12-12T11-07-37-337Z.dump before main migration. The archive hash is in backup-hash.csv. Both databases have 25 verified migration checksums. See test-migrate.txt, main-migrate.txt, main-test.json and main-after.json. Archive restore was not rehearsed.

Stop writes and preserve any newer work first. Compare the initial copies, integrated revision and current files. Reverse only Step 8 changes, retaining the concurrent feature imports, route guards, filters, tests, contracts and later edits. Do not restore the entire original tree. Keep the additive columns, migration file and history in place for code rollback. Older writers leave new snapshots null. Verify scope filters before restarting. For database recovery, verify the archive hash and restore into a separate empty database, check roles, RLS, data and compatible backend revision before any switch. Preserve the current database and reconcile later records. Never overwrite main or delete migration history.

Stop at Step 8. The next planned stage is offline synchronization.
