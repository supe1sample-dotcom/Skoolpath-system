# Step 11 completed · 12 December 2026

[ETA contract](contracts/eta-contract.md) covers the formula, example, progress, configuration, storage, APIs and accuracy limits. [Evidence](../../../recovery/step11) is local. Step 12 has not started.

## Operational findings

The read-only configuration audit found 260 active route stops. All 34 first stops have zero inbound time. Until the first arrival is confirmed, these routes lack a complete estimate. No school destination IDs are configured in this environment. Set verified inbound averages through route-stop management outside active trips and explicit destination UUIDs in ETA_SCHOOL_ROUTE_STOP_IDS before relying on those outputs. No route or client data was changed. An ambiguous or missed stop can suspend estimates. Field accuracy and client rendering were outside the synthetic checks.

## Acceptance evidence

| Criteria | Verification |
| --- | --- |
| AC-01 | Step 10 after.json matched before.json. check.py copied and rehashed 117 maintained files. No concurrent backend service was observed. |
| AC-02–08 | [Algorithm tests](../tests/eta.test.js) cover equal and unequal durations, half segment, stationary fallback, absent route, unknown duration, close stops and missed fixes. [Lifecycle](../tests/lifecycle.js) checks pickup, drop, jitter and stored estimates. [GPS input](../tests/gps-connectivity.js) verifies active provenance and sequence. [Management](../tests/management.test.js) verifies original trip order after a route reorder. |
| AC-09–13 | Lifecycle verifies a due scan, real one-second timer, unchanged capture, failed ETA write with successful GPS and recovery, held trip lock, future source guard and persisted values. SQL also guards conflicting calculated_at. GPS tests cover delayed and duplicate writes. |
| AC-14–16 | Missing input tests, one-second contact and capture expiry, null offline values, stale heartbeat without recalculation and fresh GPS restoration. |
| AC-17–19 | Two verified siblings with separate targets received 60 and 180 seconds. Fleet explicit school target returned 180. School admin stream matched fleet times. |
| AC-20–22 | Completion returned empty active estimates and refused refresh. Next trip hid old fixes. [Process restart](../tests/offline.js) recovered both estimates. Parent REST and SSE compared identifiers, times and availability. |
| AC-23–24 | Existing feature, membership, authentication, school isolation and offline replay tests passed. Parent staff-only access rejected and other school received empty ETA. |
| AC-25 | [Synthetic calculation](../../../recovery/step11/performance.json) on 200 routes of 30 stops measured 0.067 ms median and 0.097 ms p95 excluding SQL. Twenty loopback GPS requests measured 20.74 ms median and 25.53 ms p95. Combined test/server RSS samples rose from 77.43 to 79.26 MiB. Due scan took 16.84 ms. By code inspection a normal live ETA uses one input query and one batched write plus savepoint and release. An arrival adds one update. This is a small workload, not a capacity guarantee. |
| AC-26 | [Single full run](../../../recovery/step11/tests.log) on school_bus_tracking_test passed 29 in 59.19 s with zero failed, cancelled or skipped. ETA deferred Error is the deliberate write fault. Focused runs preceded the suite. An initial timing issue was resolved by evaluating GPS freshness against the database clock in etaInput. |
| AC-27 | Migrations 026 and 027 passed isolated tests before main application. Migration 027 preserves insert validation while allowing updates after route reorder. The owner backup hit forced RLS. The incomplete archive was isolated as invalid. A local administrator dump at backups/step11-before.dump passed pg_restore listing and full archive decoding with 30 table data entries including the migration ledger. SHA-256 in backup.log. No restore was performed. Main preapply matched before. All 29 table digests and 7,507 rows matched afterward with all 27 checksums verified. No existing trip progress rows were present on main. |
| AC-28 | before.json and after.json record identical SHA-256 values for 291 protected files and matching inventories for 134 directories. |
| AC-29–30 | [OpenAPI validation](../../../recovery/step11/openapi.json) verified 84 runtime operations and 184 examples. Contracts, mappings, project indexes and status updated. Rollback below. |

## Recovery

Stop the API and preserve later changes and a fresh database backup. Compare recovery/step11/after.json to current hashes. Restore changed pre-existing source, tests and documentation from recovery/step11/copy at project-relative paths. Archive Step 11-only source, tests and docs separately. Keep both applied migrations and the ledger intact. The nullable fields and validation trigger can remain with the older backend. Remove optional ETA settings, run the restored isolated regression suite and restart. The old writer uses legacy estimates, so avoid serving new clients against it. Before re-enabling Step 11, verify live source and evaluation alignment. Never restore over newer trip data. For disaster recovery restore the verified pre-step dump into a separate database using [backup guidance](BACKUP_RESTORE.md), validate counts against main-before.json and reconcile subsequent records before cutover. Leave protected applications untouched.
