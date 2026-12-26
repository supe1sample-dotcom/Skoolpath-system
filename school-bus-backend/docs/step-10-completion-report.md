# Step 10 completed

12 December 2026. The [GPS contract](contracts/gps-connectivity-contract.md) defines the read model, thresholds, sample payload, permissions and future ETA interface. The existing 90-second defaults and legacy ETA writer remain in place. The new heartbeat is optional and conductor-only. No client adoption, hardware connectivity, ETA worker or stop detection is claimed.

## Acceptance evidence

Evidence is stored in [recovery/step10](../../../recovery/step10). The previous [Step 9.2 report](step-092-completion-report.md) and after manifest were checked before editing. The observed Node process was the artifact host, with no concurrent backend development process observed.

| Criteria | Result and checks |
| --- | --- |
| AC-01 | Passed. before.json matched Step 9.2 after.json. check.py verified every copied source hash. |
| AC-02 through AC-09 | Passed. [GPS checks](../tests/gps-connectivity.js) cover malformed fields, zero motion, payload size, rate window, rollback after history insertion, identical and conflicting IDs, simultaneous writes and older captures. [Offline checks](../tests/offline.js) verify history counts and acknowledgments. |
| AC-10 through AC-14 | Passed. One-second test thresholds produced online/fresh then offline/stale on one open stream. Duplicate replay left the session offline. Heartbeat restored contact with unchanged stale coordinates. Fresh queued GPS preserved contact time. |
| AC-15 and AC-16 | Passed. Lifecycle verifies end cleanup, next-trip masking and previous-trip history. Offline tests include completed-trip GPS, undo, replay and attendance restrictions. |
| AC-17 through AC-20 | Passed. Fleet and admin projections matched. Other-school bus and write checks, parent links, unrelated conductor trips, revoked rights and feature policy were exercised in management and Oakridge suites. |
| AC-21 and AC-22 | Passed. The tenant-scoped ETA read matched the active route, fix and ordered stop configuration. Parent and staff streams matched REST tracking fields. |
| AC-23 | Passed. An independent server process recovered persisted capture and contact times. Retry after process replacement remained duplicate. |
| AC-24 | Passed. Twenty sequential synthetic loopback requests in the isolated management fixture measured 17.17 ms median and 22.61 ms p95. Combined test and server process RSS sampled before and after requests went from 77.27 MiB to a sampled peak of 79.04 MiB. This short run cannot establish sustained capacity. |
| AC-25 | Passed. [Full run](../../../recovery/step10/tests.log) on school_bus_tracking_test passed 26 with zero failures, cancellations or skips in 62.06 seconds. |
| AC-26 | Passed. Read-only main-before.json and main-after.json matched across 29 table counts and full-row digests, constraints and 25 verified migration checksums. No migration, main write or restore. |
| AC-27 | Passed. before.json and after.json match all 291 app file hashes and 134 directories. |
| AC-28 and AC-29 | Passed. Updated project indexes, application mappings and contracts. [OpenAPI verification](../../../recovery/step10/openapi.json) covers 84 runtime operations and 184 examples. Recovery instructions follow. |

## Rollback

Stop the backend. Compare current hashes to after.json and preserve any later edits separately. Manifest paths resolve from school-bus-backend. For entries that changed since before.json, restore the verified pre-edit file from copy at its project-relative path. Archive only new Step 10 files listed in after.json and absent from before.json after verifying hashes. Leave app files and database history untouched. Remove optional GPS threshold overrides if configured. Run npm test in the backend, validate the restored 83 operations with the Step 9 validator and restart. Clients must stop using the heartbeat endpoint when rolling back. Existing database records require no reversal.
